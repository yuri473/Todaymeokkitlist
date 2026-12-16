package com.todaymeokkit.service;

import com.todaymeokkit.api.ApiError;
import com.todaymeokkit.api.ApiException;
import com.todaymeokkit.config.AppProperties;
import com.todaymeokkit.domain.*;
import com.todaymeokkit.repository.RoomMenuRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 방장 대기실 CSV 후보 추가 (명세 §9, FR-06).
 * 헤더 name,category. 파일 안 중복과 기존 후보(별칭 포함) 중복, 문법·인코딩 오류를 행 번호와 함께 돌려준다.
 * 모든 행이 유효할 때만, 방 잠금 아래에서 상태와 누적 한도를 다시 확인하고 한 번에 반영한다. 원본은 저장하지 않는다.
 */
@Service
public class CsvImportService {
    public static final int MAX_BYTES = 64 * 1024;
    public static final int MAX_CSV_MENUS = 36;

    public record Added(String id, String name, String category) {}
    public record ImportResult(List<Added> added, int csvTotal, RoomView room) {}

    private final RoomAccess access;
    private final RoomViewAssembler views;
    private final RoomMenuRepository roomMenus;
    private final MenuCatalog menuCatalog;
    private final GuestService guestService;
    private final Clock clock;

    public CsvImportService(RoomAccess access, RoomViewAssembler views, RoomMenuRepository roomMenus,
                            MenuCatalog menuCatalog, GuestService guestService, Clock clock, AppProperties props) {
        this.access = access;
        this.views = views;
        this.roomMenus = roomMenus;
        this.menuCatalog = menuCatalog;
        this.guestService = guestService;
        this.clock = clock;
    }

    @Transactional
    public ImportResult importCsv(Actor actor, String code, byte[] bytes) {
        if (bytes.length > MAX_BYTES) {
            throw new ApiException(HttpStatus.PAYLOAD_TOO_LARGE, "FILE_TOO_LARGE", "CSV 파일은 64KB 이하로 올려 주세요.");
        }
        // 1) 잠그기 전에 파일만으로 검사할 수 있는 것
        List<CsvSupport.Row> rows;
        try {
            rows = CsvSupport.parse(CsvSupport.decodeUtf8(bytes));
        } catch (CsvSupport.CsvSyntaxException e) {
            throw rowErrors(List.of(new ApiError.RowError(e.line(), e.getMessage())));
        }
        if (rows.isEmpty() || !header(rows.get(0))) {
            throw rowErrors(List.of(new ApiError.RowError(1, "첫 줄은 name,category 헤더여야 해요.")));
        }

        // catalogMenuId: 카탈로그 메뉴와 같은 이름이면 그 menu.id (DB 반영 전이면 null). 공용 menu에는 등록하지 않는다.
        record Candidate(int line, String name, String key, MenuCategory category, Long catalogMenuId, String familyKey) {}
        List<Candidate> candidates = new ArrayList<>();
        List<ApiError.RowError> errors = new ArrayList<>();
        Map<String, Integer> seenInFile = new HashMap<>();
        for (CsvSupport.Row row : rows.subList(1, rows.size())) {
            if (row.fields().size() != 2) {
                errors.add(new ApiError.RowError(row.line(), "열은 name,category 두 개여야 해요."));
                continue;
            }
            String name = TextRules.clean(row.fields().get(0), 1, 60);
            if (name == null) {
                errors.add(new ApiError.RowError(row.line(), "메뉴 이름은 1–60자, 제어문자 없이 입력해 주세요."));
                continue;
            }
            MenuCategory category;
            try {
                category = MenuCategory.valueOf(row.fields().get(1).strip());
            } catch (IllegalArgumentException e) {
                errors.add(new ApiError.RowError(row.line(), "분류는 KOREAN, CHINESE, JAPANESE, WESTERN, OTHER 중 하나예요."));
                continue;
            }
            String normalized = MenuKeys.normalize(name);
            Optional<MenuCatalog.Found> catalog = menuCatalog.resolve(name);
            String key = catalog.map(MenuCatalog.Found::canonicalKey).orElse(normalized);
            Integer first = seenInFile.putIfAbsent(key, row.line());
            if (first != null) {
                errors.add(new ApiError.RowError(row.line(), first + "행과 같은 메뉴예요."));
                continue;
            }
            candidates.add(new Candidate(row.line(), name, key, category, catalog.map(MenuCatalog.Found::menuId).orElse(null),
                    catalog.map(MenuCatalog.Found::familyKey).orElse(null)));
        }

        // 2) 방 잠금 후 상태·권한·기존 후보·누적 한도를 다시 확인
        BattleRoom room = access.lock(code);
        Participant me = access.requireHost(room, actor);
        if (room.getState() != RoomState.LOBBY) {
            throw new ApiException(HttpStatus.CONFLICT, "ROOM_ALREADY_STARTED", "대기실에서만 CSV를 올릴 수 있어요.");
        }
        List<RoomMenu> existing = roomMenus.findByRoomIdOrderByPosition(room.getId());
        Map<String, RoomMenu> byKey = new HashMap<>();
        existing.forEach(m -> byKey.put(m.getNameKey(), m));
        for (Candidate c : candidates) {
            RoomMenu dup = byKey.get(c.key());
            if (dup != null) errors.add(new ApiError.RowError(c.line(), "이미 후보에 있는 메뉴예요. (" + dup.getName() + ")"));
        }
        if (!errors.isEmpty()) {
            errors.sort(Comparator.comparingInt(ApiError.RowError::row));
            throw rowErrors(errors);
        }
        if (candidates.isEmpty()) {
            throw rowErrors(List.of(new ApiError.RowError(2, "추가할 메뉴가 없어요.")));
        }
        long csvCount = existing.stream().filter(m -> m.getOrigin() == MenuOrigin.CSV).count();
        if (csvCount + candidates.size() > MAX_CSV_MENUS) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "CSV_LIMIT",
                    "CSV로 추가할 수 있는 메뉴는 모두 " + MAX_CSV_MENUS + "개까지예요. (지금 " + csvCount + "개)");
        }

        // 3) 한 번에 반영
        int position = roomMenus.maxPosition(room.getId());
        List<Added> added = new ArrayList<>();
        for (Candidate c : candidates) {
            RoomMenu m = roomMenus.save(RoomMenu.csv(room.getId(), c.key(), c.name(), c.category(),
                    c.catalogMenuId(), ++position, c.familyKey()));
            added.add(new Added(m.getId().toString(), m.getName(), m.getCategory().name()));
        }
        roomMenus.flush();
        Instant now = Instant.now(clock);
        room.touchActivity(now);
        room.changeVersion();
        guestService.touch(actor.guestId());
        return new ImportResult(added, (int) csvCount + added.size(), views.build(room, me, now));
    }

    /** 대기실에서 CSV로 추가한 후보만 지운다. */
    @Transactional
    public void removeCsvMenu(Actor actor, String code, String menuIdText) {
        BattleRoom room = access.lock(code);
        access.requireHost(room, actor);
        if (room.getState() != RoomState.LOBBY) {
            throw new ApiException(HttpStatus.CONFLICT, "ROOM_ALREADY_STARTED", "대기실에서만 지울 수 있어요.");
        }
        Long id;
        try {
            id = Long.valueOf(menuIdText);
        } catch (NumberFormatException e) {
            throw RoomAccess.invalid("menuId", "잘못된 ID예요.");
        }
        RoomMenu menu = roomMenus.findById(id).filter(m -> m.getRoomId().equals(room.getId()))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "MENU_NOT_FOUND", "이 방의 메뉴가 아니에요."));
        if (menu.getOrigin() != MenuOrigin.CSV) {
            throw RoomAccess.invalid("menuId", "CSV로 추가한 메뉴만 지울 수 있어요.");
        }
        roomMenus.delete(menu);
        Instant now = Instant.now(clock);
        room.touchActivity(now);
        room.changeVersion();
        guestService.touch(actor.guestId());
    }

    private static boolean header(CsvSupport.Row row) {
        return row.fields().size() == 2
                && "name".equals(row.fields().get(0).strip().toLowerCase(Locale.ROOT))
                && "category".equals(row.fields().get(1).strip().toLowerCase(Locale.ROOT));
    }

    private static ApiException rowErrors(List<ApiError.RowError> errors) {
        return new ApiException(HttpStatus.BAD_REQUEST, "CSV_INVALID",
                "CSV에 고칠 곳이 있어요. 아무것도 추가하지 않았어요.", Map.of(), errors);
    }
}
