package com.todaymeokkit.duel;

import com.todaymeokkit.duel.photo.DuelPhotos;

import com.todaymeokkit.api.ApiException;
import com.todaymeokkit.duel.DuelRoom.Player;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Service;

/**
 * 메뉴 배틀 요청 처리: 방 찾기, 참가 쿠키 발급·확인, 방 객체 호출.
 * 게스트 식별용 DB 행(guest_identity)을 만들지 않고, 방마다 무작위 참가 토큰을 HttpOnly 쿠키
 * (Path=/api/duels/{code})로 준다 (docs/CONTRACT.md §9.1). 음식 DB·일반 방·기록과 연결하지 않는다.
 */
@Service
public class DuelService {
    public static final String COOKIE = "TMK_DUEL";
    private static final SecureRandom TOKENS = new SecureRandom();

    private final DuelStore store;
    private final DuelPhotos photos;
    private final Clock clock;

    public DuelService(DuelStore store, DuelPhotos photos, Clock clock) {
        this.store = store;
        this.photos = photos;
        this.clock = clock;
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

    /** photoId는 사진 검색에서 받은 번호. 만료됐거나 모르는 번호면 사진 없이 추가한다(진행을 막지 않음). */
    public Map<String, Object> cheer(String code, String candidateId, String name, String photoId, HttpServletRequest req) {
        DuelRoom room = room(code);
        Player p = require(room, req);
        DuelPhotos.Photo photo = photoId == null ? null : photos.find(photoId).orElse(null);
        room.cheer(p, candidateId, name, photo, now());
        return room.view(p, now());
    }

    /** 배틀 참가자만, 방마다 1분에 20번까지 검색한다. 키가 없거나 실패하면 빈 목록. */
    public Map<String, Object> searchPhotos(String code, String rawQuery, HttpServletRequest req) {
        DuelRoom room = room(code);
        require(room, req);
        String query = com.todaymeokkit.domain.TextRules.clean(rawQuery, 1, 40);
        if (query == null) throw DuelRoom.invalid("q", "메뉴 이름은 1–40자로 입력해 주세요.");
        if (!photos.enabled()) return Map.of("enabled", false, "photos", List.of());
        if (!room.photoQuota(now())) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "RATE_LIMITED", "잠시 후 다시 검색해 주세요.");
        }
        return Map.of("enabled", true, "photos", photos.search(query));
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
