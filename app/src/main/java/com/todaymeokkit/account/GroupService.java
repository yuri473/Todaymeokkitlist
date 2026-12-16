package com.todaymeokkit.account;

import com.todaymeokkit.api.ApiException;
import com.todaymeokkit.domain.*;
import com.todaymeokkit.repository.*;
import com.todaymeokkit.service.MenuCatalog;
import com.todaymeokkit.service.Payloads;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 개인 메뉴 목록과 모임 (명세 §5).
 * - 만들면 대표 20개로 채운다. 소유자만 목록 수정·초대 링크·멤버 관리
 * - 멤버는 날짜·최종 메뉴 요약만 본다(가입 전 기록 포함). 방 상세는 당시 참여자만
 * - 교체 추천: 최근 완료 방 5개 중 2개 이상에서 1차 합집합에 든 메뉴가 현재 20개에 없을 때
 */
@Service
public class GroupService {
    public static final int SIZE = 20;
    private static final int RECENT = 5, MIN_ROOMS = 2;
    private static final SecureRandom RANDOM = new SecureRandom();
    /** 모임 초대 링크 유효 시간. 일반 방·배틀 초대와는 별개다. */
    public static final Duration INVITE_TTL = Duration.ofHours(24);

    public record Summary(String id, String name, boolean owner, int memberCount) {}
    public record MenuItem(int position, String menuId, String name, String nameEn, String category) {}
    public record Member(String userId, String displayName, boolean owner, Instant joinedAt) {}
    /** finalMenu: 결과 한 줄 이름(복수 결과는 " · "로 연결, 미결정은 null). resultType: RoomResults.Type. */
    public record History(Instant closedAt, String finalMenu, String finalMenuEn, String code, boolean participated,
                          String resultType, List<com.todaymeokkit.service.RoomResults.Item> items,
                          List<String> people, int guests) {}
    public record Recommendation(String key, String name, String nameEn, String category, int rooms) {}
    public record Detail(String id, String name, boolean owner, List<MenuItem> menus, List<Member> members,
                         List<History> history, List<Recommendation> recommendations) {}
    public record IssuedInvite(String token, Instant expiresAt) {}
    public record InvitePreview(String groupId, String name, String ownerName, int memberCount, boolean member) {}

    private final MenuGroupRepository groups;
    private final GroupMemberRepository members;
    private final GroupMenuRepository groupMenus;
    private final MenuRepository menus;
    private final MenuCatalog menuCatalog;
    private final AppUserRepository users;
    private final BattleRoomRepository rooms;
    private final com.todaymeokkit.service.RoomResults results;
    private final RoomMenuRepository roomMenus;
    private final RoomPhaseRepository phases;
    private final ParticipantRepository participants;
    private final Payloads payloads;
    private final Clock clock;

    public GroupService(MenuGroupRepository groups, GroupMemberRepository members, GroupMenuRepository groupMenus,
                        MenuRepository menus, MenuCatalog menuCatalog, AppUserRepository users, BattleRoomRepository rooms,
                        com.todaymeokkit.service.RoomResults results, RoomMenuRepository roomMenus, RoomPhaseRepository phases,
                        ParticipantRepository participants, Payloads payloads, Clock clock) {
        this.groups = groups;
        this.members = members;
        this.groupMenus = groupMenus;
        this.menus = menus;
        this.menuCatalog = menuCatalog;
        this.users = users;
        this.rooms = rooms;
        this.results = results;
        this.roomMenus = roomMenus;
        this.phases = phases;
        this.participants = participants;
        this.payloads = payloads;
        this.clock = clock;
    }

    // ---------------------------------------------------------------- 만들기·조회

    @Transactional
    public Summary create(Long userId, String rawName) {
        String name = TextRules.clean(rawName, 1, 40);
        if (name == null) throw invalid("name", "목록 이름은 1–40자로 입력해 주세요.");
        MenuGroup g = groups.save(new MenuGroup(userId, name));
        members.save(new GroupMember(g.getId(), userId, Instant.now(clock))); // 소유자도 멤버로 저장
        int pos = 1;
        for (Menu m : menus.findByDefaultPositionNotNullOrderByDefaultPosition()) {
            groupMenus.save(new GroupMenu(g.getId(), pos++, m.getId()));
        }
        return new Summary(g.getId().toString(), g.getName(), true, 1);
    }

    @Transactional(readOnly = true)
    public List<Summary> mine(Long userId) {
        return groups.findByMember(userId).stream()
                .map(g -> new Summary(g.getId().toString(), g.getName(), g.isOwner(userId), members.countByGroupId(g.getId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public Detail detail(Long userId, String groupIdText) {
        MenuGroup g = requireMember(userId, groupIdText);
        boolean owner = g.isOwner(userId);
        List<MenuItem> items = currentMenus(g.getId());
        List<Member> memberList = members.findByGroupIdOrderByJoinedAt(g.getId()).stream()
                .map(m -> new Member(m.getUserId().toString(),
                        users.findById(m.getUserId()).map(AppUser::getDisplayName).orElse("?"),
                        g.isOwner(m.getUserId()), m.getJoinedAt()))
                .toList();
        List<History> history = new ArrayList<>();
        for (BattleRoom r : rooms.findClosedByGroup(g.getId(), RoomState.CLOSED)) {
            var result = results.of(r).orElseThrow();
            boolean participated = participants.findByRoomIdAndUserId(r.getId(), userId).filter(Participant::isActive).isPresent();
            // 날짜·최종 메뉴만. 방 코드는 당시 참여자에게만(상세는 참여자 전용)
            // 실제 참여한 회원(방 닉네임)과 게스트 수. 지금 모임 회원 전체를 과거 참가자로 보이지 않는다 (§11.3)
            List<String> people = new ArrayList<>();
            int guests = 0;
            for (Participant p : participants.findByRoomIdOrderById(r.getId())) {
                if (!p.isActive()) continue;
                if (p.getUserId() != null) people.add(p.getNickname()); else guests++;
            }
            history.add(new History(r.getClosedAt(), result.label(false), result.label(true),
                    participated ? r.getCode() : null, participated, result.type().name(), result.items(), people, guests));
        }
        return new Detail(g.getId().toString(), g.getName(), owner, items, memberList, history,
                owner ? recommendations(g.getId(), items) : List.of());
    }

    // ---------------------------------------------------------------- 목록 수정 (소유자)

    /** 정확히 20개, 중복 없음, 카탈로그 메뉴만. */
    @Transactional
    public Detail replaceMenus(Long userId, String groupIdText, List<String> menuIdTexts) {
        MenuGroup g = requireOwner(userId, groupIdText, true);
        if (menuIdTexts == null || menuIdTexts.size() != SIZE) throw invalid("menuIds", "메뉴는 정확히 20개여야 해요.");
        List<Long> ids = new ArrayList<>();
        for (String t : menuIdTexts) {
            Long id = parseId(t, "menuIds");
            if (ids.contains(id)) throw invalid("menuIds", "같은 메뉴를 두 번 넣을 수 없어요.");
            if (!menus.existsById(id)) throw invalid("menuIds", "없는 메뉴예요.");
            ids.add(id);
        }
        groupMenus.deleteByGroup(g.getId());
        groupMenus.flush();
        for (int i = 0; i < ids.size(); i++) groupMenus.save(new GroupMenu(g.getId(), i + 1, ids.get(i)));
        groupMenus.flush();
        return detail(userId, groupIdText);
    }

    /** 소유자의 20개 카탈로그 목록을 CSV로 교체한다. 모든 행 검증 후 한 번에 저장한다. */
    @Transactional
    public Detail importMenus(Long userId, String groupId, byte[] bytes) {
        requireOwner(userId, groupId, true);
        if (bytes.length > 65536) throw new ApiException(HttpStatus.PAYLOAD_TOO_LARGE,
                "FILE_TOO_LARGE", "CSV 파일은 64KB 이하로 올려 주세요.");
        List<com.todaymeokkit.service.CsvSupport.Row> rows;
        try {
            rows = com.todaymeokkit.service.CsvSupport.parse(com.todaymeokkit.service.CsvSupport.decodeUtf8(bytes));
        } catch (com.todaymeokkit.service.CsvSupport.CsvSyntaxException e) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "CSV_INVALID", e.getMessage(), Map.of(),
                    List.of(new com.todaymeokkit.api.ApiError.RowError(e.line(), e.getMessage())));
        }
        if (rows.isEmpty() || !rows.get(0).fields().equals(List.of("name", "category")))
            throw invalid("file", "첫 줄은 name,category 헤더여야 해요.");
        List<String> ids = new ArrayList<>();
        List<com.todaymeokkit.api.ApiError.RowError> errors = new ArrayList<>();
        for (var row : rows.subList(1, rows.size())) {
            if (row.fields().size() != 2) {
                errors.add(new com.todaymeokkit.api.ApiError.RowError(row.line(), "열은 name,category 두 개여야 해요."));
                continue;
            }
            // 카탈로그 이름·별칭과 정확히 같고 DB에 반영된 메뉴만 (CONTRACT §3.5)
            Menu menu = menuCatalog.resolve(row.fields().get(0)).map(MenuCatalog.Found::menuId)
                    .flatMap(menus::findById).orElse(null);
            if (menu == null || !menu.getCategory().name().equals(row.fields().get(1).strip())) {
                errors.add(new com.todaymeokkit.api.ApiError.RowError(row.line(), "카탈로그 메뉴와 분류가 일치해야 해요."));
                continue;
            }
            String id = menu.getId().toString();
            if (ids.contains(id)) errors.add(new com.todaymeokkit.api.ApiError.RowError(row.line(), "같은 메뉴를 두 번 넣을 수 없어요."));
            else ids.add(id);
        }
        if (!errors.isEmpty()) throw new ApiException(HttpStatus.BAD_REQUEST, "CSV_INVALID",
                "CSV 파일을 확인해 주세요.", Map.of(), errors);
        return replaceMenus(userId, groupId, ids);
    }

    /** 교체 추천 적용: 추천 메뉴를 position 칸에 넣는다. 카탈로그에 없던 직접 추가 메뉴는 카탈로그에 올린다. */
    @Transactional
    public Detail applyRecommendation(Long userId, String groupIdText, String key, int position) {
        MenuGroup g = requireOwner(userId, groupIdText, true);
        if (position < 1 || position > SIZE) throw invalid("position", "1–20 중 바꿀 칸을 골라 주세요.");
        List<MenuItem> current = currentMenus(g.getId());
        Recommendation rec = recommendations(g.getId(), current).stream().filter(r -> r.key().equals(key)).findFirst()
                .orElseThrow(() -> new ApiException(HttpStatus.CONFLICT, "RECOMMENDATION_GONE", "추천 목록이 바뀌었어요. 새로고침해 주세요."));
        Menu menu = menus.findByCanonicalKey(rec.key()).orElseGet(() -> {
            try {
                return menus.saveAndFlush(Menu.userAdded(rec.key(), rec.name(), MenuCategory.valueOf(rec.category()),
                        "group:" + g.getId()));
            } catch (DataIntegrityViolationException e) {
                return menus.findByCanonicalKey(rec.key()).orElseThrow();
            }
        });
        List<String> ids = new ArrayList<>(current.stream().map(MenuItem::menuId).toList());
        ids.set(position - 1, menu.getId().toString());
        return replaceMenus(userId, groupIdText, ids);
    }

    // ---------------------------------------------------------------- 초대·가입·탈퇴

    /**
     * 초대 토큰 발급/회전. 원문은 이번 응답에서만 보이고 DB에는 해시만 남는다.
     * 발급 후 24시간 유효하고, 새로 발급하면 이전 링크는 바로 무효가 된다(이미 가입한 멤버는 그대로).
     */
    @Transactional
    public IssuedInvite rotateInvite(Long userId, String groupIdText) {
        MenuGroup g = requireOwner(userId, groupIdText, true);
        byte[] raw = new byte[32];
        RANDOM.nextBytes(raw);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
        Instant expiresAt = Instant.now(clock).plus(INVITE_TTL);
        g.rotateInvite(hash(token), expiresAt);
        return new IssuedInvite(token, expiresAt);
    }

    /** 이미 멤버면 만료된 링크여도 모임으로 보낸다. 멤버가 아니면 만료 여부를 검사한다. */
    @Transactional(readOnly = true)
    public InvitePreview preview(Long userId, String token) {
        MenuGroup g = byToken(token);
        if (!members.existsByGroupIdAndUserId(g.getId(), userId)) requireUsable(g);
        String owner = users.findById(g.getOwnerId()).map(AppUser::getDisplayName).orElse("?");
        return new InvitePreview(g.getId().toString(), g.getName(), owner, members.countByGroupId(g.getId()),
                members.existsByGroupIdAndUserId(g.getId(), userId));
    }

    public record AcceptResult(String groupId, boolean created) {}

    @Transactional
    public AcceptResult accept(Long userId, String token) {
        MenuGroup g = byToken(token);
        if (members.existsByGroupIdAndUserId(g.getId(), userId)) return new AcceptResult(g.getId().toString(), false);
        requireUsable(g);
        try {
            members.saveAndFlush(new GroupMember(g.getId(), userId, Instant.now(clock)));
        } catch (DataIntegrityViolationException e) { // 동시 가입
            return new AcceptResult(g.getId().toString(), false);
        }
        return new AcceptResult(g.getId().toString(), true);
    }

    /** 본인 탈퇴 또는 소유자의 내보내기. 소유자는 탈퇴할 수 없다(소유자 이전은 이번 버전 제외). */
    @Transactional
    public void removeMember(Long userId, String groupIdText, String targetText) {
        MenuGroup g = requireMember(userId, groupIdText);
        Long target = parseId(targetText, "userId");
        if (g.isOwner(target)) {
            throw new ApiException(HttpStatus.CONFLICT, "OWNER_CANNOT_LEAVE", "소유자는 모임을 나갈 수 없어요.");
        }
        if (!target.equals(userId) && !g.isOwner(userId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "OWNER_ONLY", "목록 소유자만 할 수 있어요.");
        }
        GroupMember.Key key = new GroupMember.Key(g.getId(), target);
        if (!members.existsById(key)) throw new ApiException(HttpStatus.NOT_FOUND, "MEMBER_NOT_FOUND", "모임 멤버가 아니에요.");
        members.deleteById(key);
    }

    // ---------------------------------------------------------------- 방에서 쓰기

    /** 방 대기실에서 쓸 목록의 메뉴. 현재 멤버만 쓸 수 있다. */
    @Transactional(readOnly = true)
    public List<Menu> menusForRoom(Long userId, Long groupId) {
        if (userId == null || !members.existsByGroupIdAndUserId(groupId, userId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "GROUP_MEMBER_ONLY", "이 메뉴 목록의 멤버만 쓸 수 있어요.");
        }
        List<Menu> out = new ArrayList<>();
        for (GroupMenu gm : groupMenus.findByGroupIdOrderByPosition(groupId)) menus.findById(gm.getMenuId()).ifPresent(out::add);
        return out;
    }

    // ---------------------------------------------------------------- 내부

    private List<MenuItem> currentMenus(Long groupId) {
        List<MenuItem> items = new ArrayList<>();
        for (GroupMenu gm : groupMenus.findByGroupIdOrderByPosition(groupId)) {
            menus.findById(gm.getMenuId()).ifPresent(m -> items.add(new MenuItem(gm.getPosition(), m.getId().toString(),
                    m.getName(), m.getNameEn(), m.getCategory().name())));
        }
        return items;
    }

    /** 최근 완료 방 5개에서, 방별 1차 합집합(같은 방 중복은 1회)에 든 횟수가 2 이상이고 현재 목록에 없는 메뉴. */
    private List<Recommendation> recommendations(Long groupId, List<MenuItem> current) {
        Set<String> currentKeys = new HashSet<>();
        for (MenuItem item : current) menus.findById(Long.valueOf(item.menuId())).ifPresent(m -> currentKeys.add(m.getCanonicalKey()));
        Map<String, Integer> counts = new HashMap<>();
        Map<String, RoomMenu> sample = new HashMap<>();
        List<BattleRoom> recent = rooms.findClosedByGroup(groupId, RoomState.CLOSED).stream().limit(RECENT).toList();
        for (BattleRoom r : recent) {
            Set<String> union = new HashSet<>();
            phases.findFirstByRoomIdAndKindOrderByAttemptDesc(r.getId(), PhaseKind.SUGGEST)
                    .filter(ph -> ph.getOutcome() != null && !ph.getOutcome().contains("\"aborted\""))
                    .ifPresent(ph -> {
                        for (Long id : payloads.read(ph.getOutcome(), Payloads.Outcome.class).next()) {
                            roomMenus.findById(id).ifPresent(m -> {
                                union.add(m.getNameKey());
                                sample.putIfAbsent(m.getNameKey(), m);
                            });
                        }
                    });
            union.forEach(k -> counts.merge(k, 1, Integer::sum));
        }
        return counts.entrySet().stream()
                .filter(e -> e.getValue() >= MIN_ROOMS && !currentKeys.contains(e.getKey()))
                .map(e -> {
                    RoomMenu m = sample.get(e.getKey());
                    return new Recommendation(e.getKey(), m.getName(), m.getNameEn(), m.getCategory().name(), e.getValue());
                })
                .sorted(Comparator.comparingInt(Recommendation::rooms).reversed().thenComparing(Recommendation::name))
                .toList();
    }

    private MenuGroup requireMember(Long userId, String groupIdText) {
        Long id = parseId(groupIdText, "groupId");
        MenuGroup g = groups.findById(id).orElseThrow(GroupService::notFound);
        if (!members.existsByGroupIdAndUserId(id, userId)) throw notFound(); // 존재 여부도 숨긴다
        return g;
    }

    private MenuGroup requireOwner(Long userId, String groupIdText, boolean lock) {
        Long id = parseId(groupIdText, "groupId");
        MenuGroup g = (lock ? groups.findByIdForUpdate(id) : groups.findById(id)).orElseThrow(GroupService::notFound);
        if (!members.existsByGroupIdAndUserId(id, userId)) throw notFound();
        if (!g.isOwner(userId)) throw new ApiException(HttpStatus.FORBIDDEN, "OWNER_ONLY", "목록 소유자만 할 수 있어요.");
        return g;
    }

    private MenuGroup byToken(String token) {
        byte[] h = token == null || token.length() != 43 ? null : hash(token);
        if (h == null) throw new ApiException(HttpStatus.NOT_FOUND, "INVITE_NOT_FOUND", "초대 링크가 올바르지 않거나 새로 바뀌었어요.");
        return groups.findByInviteHash(h)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "INVITE_NOT_FOUND", "초대 링크가 올바르지 않거나 새로 바뀌었어요."));
    }

    private void requireUsable(MenuGroup g) {
        if (!g.inviteUsableAt(Instant.now(clock))) {
            throw new ApiException(HttpStatus.GONE, "INVITE_EXPIRED", "초대 링크가 만료됐어요. 모임장에게 새 링크를 받아 주세요.");
        }
    }

    private static byte[] hash(String token) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.US_ASCII));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Long parseId(String text, String field) {
        try {
            return Long.valueOf(text);
        } catch (RuntimeException e) {
            throw invalid(field, "잘못된 ID예요.");
        }
    }

    private static ApiException invalid(String field, String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, "INVALID_INPUT", message, Map.of(field, message));
    }

    private static ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "GROUP_NOT_FOUND", "메뉴 목록을 찾을 수 없어요.");
    }
}
