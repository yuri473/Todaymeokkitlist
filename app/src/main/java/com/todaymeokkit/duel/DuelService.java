package com.todaymeokkit.duel;

import com.todaymeokkit.duel.photo.DuelPhotos;

import com.todaymeokkit.api.ApiException;
import com.todaymeokkit.catalog.CatalogQuery;
import com.todaymeokkit.catalog.CatalogSnapshot;
import com.todaymeokkit.duel.DuelRoom.Player;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Service;

/**
 * 메뉴 배틀 요청 처리: 방 찾기, 참가 쿠키 발급·확인, 방 객체 호출.
 * 게스트 식별용 DB 행(guest_identity)을 만들지 않고, 방마다 무작위 참가 토큰을 HttpOnly 쿠키
 * (Path=/api/duels/{code})로 준다 (docs/CONTRACT.md §9.1). 일반 방·기록과 연결하지 않고 DB에 쓰지 않는다.
 * 음식 카탈로그는 읽기만 한다: 입력한 이름이 카탈로그 표준 이름·별칭과 정확히 같으면 표준 이름과 카탈로그 사진을 쓴다.
 * 카탈로그에 없는 이름(브랜드·가게 메뉴 등)도 그대로 후보가 되며 공용 카탈로그에 등록하지 않는다.
 */
@Service
public class DuelService {
    public static final String COOKIE = "TMK_DUEL";
    private static final SecureRandom TOKENS = new SecureRandom();

    private final DuelStore store;
    private final DuelPhotos photos;
    private final Clock clock;
    private final CatalogQuery catalog;

    @org.springframework.beans.factory.annotation.Autowired
    public DuelService(DuelStore store, DuelPhotos photos, Clock clock, ObjectProvider<CatalogQuery> catalog) {
        this(store, photos, clock, catalog.getIfAvailable());
    }

    DuelService(DuelStore store, DuelPhotos photos, Clock clock, CatalogQuery catalog) {
        this.store = store;
        this.photos = photos;
        this.clock = clock;
        this.catalog = catalog;
    }

    /** 이름·별칭이 정확히 같은 카탈로그 메뉴(공백 무시). 카탈로그가 없거나 일치하지 않으면 빈 값. */
    Optional<CatalogSnapshot.Menu> catalogMenu(String name) {
        if (catalog == null || name == null) return Optional.empty();
        return catalog.resolve(name).filter(CatalogSnapshot.Menu::active);
    }

    public Map<String, Object> create(String nickname, HttpServletRequest req, HttpServletResponse res) {
        DuelRoom room = store.create();
        try {
            String token = newToken();
            Player p = room.join(nickname, token, now());
            issue(room, token, req, res);
            return room.view(p, now());
        } catch (RuntimeException e) {
            store.remove(room); // 잘못된 닉네임이면 빈 방을 남기지 않는다
            throw e;
        }
    }

    public Map<String, Object> state(String code, HttpServletRequest req) {
        DuelRoom room = room(code);
        return room.view(me(room, req), now());
    }

    /** 이미 이 방 참가자(쿠키 일치)면 다시 들어온 것으로 보고 그대로 돌려준다(재접속). */
    public Map<String, Object> join(String code, String nickname, HttpServletRequest req, HttpServletResponse res) {
        DuelRoom room = room(code);
        Player existing = me(room, req);
        if (existing != null) return room.view(existing, now());
        String token = newToken();
        Player p = room.join(nickname, token, now());
        issue(room, token, req, res);
        return room.view(p, now());
    }

    public Map<String, Object> leave(String code, HttpServletRequest req, HttpServletResponse res) {
        DuelRoom room = room(code);
        room.leave(require(room, req), now());
        res.addHeader("Set-Cookie", cookie(room, "", 0, req).toString());
        if (room.isEmpty()) store.remove(room);
        return room.view(null, now());
    }

    /**
     * photoId는 사진 검색에서 받은 번호. 만료됐거나 모르는 번호면 사진 없이 추가한다(진행을 막지 않음).
     * 빈 문자열("")은 '사진 없이'를 고른 것이고, null(고르지 않음)이면 카탈로그 메뉴의 사진이 있을 때 그 사진을 쓴다.
     * 카탈로그 사진 번호는 입력한 이름이 바로 그 메뉴일 때만 받는다(다른 음식 사진이 붙지 않게).
     */
    public Map<String, Object> cheer(String code, String candidateId, String name, String photoId, HttpServletRequest req) {
        DuelRoom room = room(code);
        Player p = require(room, req);
        String finalName = name;
        DuelPhotos.Photo photo = null;
        if (candidateId == null) {
            Optional<CatalogSnapshot.Menu> menu = catalogMenu(com.todaymeokkit.domain.TextRules.clean(name, 1, 40));
            if (menu.isPresent()) finalName = menu.get().nameKo();
            String key = menu.map(CatalogSnapshot.Menu::catalogKey).orElse(null);
            String picked = DuelPhotos.catalogKey(photoId);
            if (photoId == null) {
                photo = key == null ? null : photos.catalog(key).orElse(null);
            } else if (picked != null) {
                photo = picked.equals(key) ? photos.catalog(key).orElse(null) : null;
            } else if (!photoId.isEmpty()) {
                photo = photos.find(photoId).orElse(null);
            }
        }
        room.cheer(p, candidateId, finalName, photo, now());
        return room.view(p, now());
    }

    /** 배틀 참가자만, 방마다 1분에 20번까지 검색한다. 키가 없거나 실패하면 빈 목록. */
    public Map<String, Object> searchPhotos(String code, String rawQuery, HttpServletRequest req) {
        DuelRoom room = room(code);
        require(room, req);
        String query = com.todaymeokkit.domain.TextRules.clean(rawQuery, 1, 40);
        if (query == null) throw DuelRoom.invalid("q", "메뉴 이름은 1–40자로 입력해 주세요.");
        Optional<CatalogSnapshot.Menu> menu = catalogMenu(query);
        Optional<DuelPhotos.Photo> own = menu.flatMap(m -> photos.catalog(m.catalogKey()));
        if (own.isPresent()) return result(true, menu.get(), List.of(own.get())); // 카탈로그 사진이 있으면 외부 검색을 하지 않는다
        if (!photos.enabled()) return result(false, menu.orElse(null), List.of());
        if (!room.photoQuota(now())) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "RATE_LIMITED", "잠시 후 다시 검색해 주세요.");
        }
        return result(true, menu.orElse(null), photos.search(query));
    }

    /** enabled: 사진을 보여 줄 수 있는가, menu: 일치한 카탈로그 표준 이름(없으면 null), photos: 사진 후보. */
    private static Map<String, Object> result(boolean enabled, CatalogSnapshot.Menu menu, List<DuelPhotos.Photo> found) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("enabled", enabled);
        m.put("menu", menu == null ? null : menu.nameKo());
        m.put("photos", found);
        return m;
    }

    public Map<String, Object> start(String code, boolean confirm, HttpServletRequest req) {
        DuelRoom room = room(code);
        Player p = require(room, req);
        room.start(p, confirm, now());
        return room.view(p, now());
    }

    public Map<String, Object> ready(String code, HttpServletRequest req) {
        DuelRoom room = room(code);
        Player p = require(room, req);
        room.ready(p, now());
        return room.view(p, now());
    }

    public DuelRules.Params begin(String code, HttpServletRequest req) {
        DuelRoom room = room(code);
        return room.begin(require(room, req), now());
    }

    public Map<String, Object> submit(String code, List<DuelRules.Tap> taps, HttpServletRequest req) {
        DuelRoom room = room(code);
        Player p = require(room, req);
        room.submit(p, taps, now());
        return room.view(p, now());
    }

    public Map<String, Object> rematch(String code, HttpServletRequest req) {
        DuelRoom room = room(code);
        Player p = require(room, req);
        room.rematch(p, now());
        return room.view(p, now());
    }

    public Map<String, Object> again(String code, HttpServletRequest req) {
        DuelRoom room = room(code);
        Player p = require(room, req);
        room.again(p, now());
        return room.view(p, now());
    }

    // ---------------------------------------------------------------- 도우미

    public static ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "DUEL_NOT_FOUND", "배틀방을 찾을 수 없어요. 끝났거나 오래되어 사라졌을 수 있어요.");
    }

    private DuelRoom room(String code) {
        return store.find(code).orElseThrow(DuelService::notFound);
    }

    private Player me(DuelRoom room, HttpServletRequest req) {
        return room.byToken(token(req), now()).orElse(null);
    }

    private Player require(DuelRoom room, HttpServletRequest req) {
        Player p = me(room, req);
        if (p == null) throw new ApiException(HttpStatus.FORBIDDEN, "DUEL_NOT_JOINED", "먼저 배틀방에 들어와 주세요.");
        return p;
    }

    private static String token(HttpServletRequest req) {
        if (req.getCookies() == null) return null;
        for (Cookie c : req.getCookies()) if (COOKIE.equals(c.getName())) return c.getValue();
        return null;
    }

    private void issue(DuelRoom room, String token, HttpServletRequest req, HttpServletResponse res) {
        res.addHeader("Set-Cookie", cookie(room, token, -1, req).toString());
    }

    /** 이 방 API 경로에만 보내는 쿠키. 브라우저를 닫으면 사라지고, 방도 서버 메모리에만 있다. */
    private static ResponseCookie cookie(DuelRoom room, String value, long maxAge, HttpServletRequest req) {
        return ResponseCookie.from(COOKIE, value)
                .path(req.getContextPath() + "/api/duels/" + room.code())
                .httpOnly(true).secure(req.isSecure()).sameSite("Lax").maxAge(maxAge).build();
    }

    private static String newToken() {
        byte[] b = new byte[24];
        TOKENS.nextBytes(b);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(b);
    }

    private Instant now() {
        return Instant.now(clock);
    }
}
