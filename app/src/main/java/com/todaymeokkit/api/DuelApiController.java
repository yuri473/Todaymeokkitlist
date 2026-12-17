package com.todaymeokkit.api;

import com.todaymeokkit.domain.RoomCode;
import com.todaymeokkit.duel.DuelRules;
import com.todaymeokkit.duel.DuelService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * 메뉴 배틀 REST API (docs/CONTRACT.md §9). 로그인 없이 쓸 수 있고, 참가자는 방별 HttpOnly 쿠키로 구분한다.
 * 상태는 서버 메모리에만 있다. 변경 요청은 바뀐 상태 전체를 돌려준다.
 */
@RestController
@RequestMapping("/api/duels")
public class DuelApiController {
    private final DuelService duels;
    private final com.todaymeokkit.duel.photo.DuelPhotos photos;

    public DuelApiController(DuelService duels, com.todaymeokkit.duel.photo.DuelPhotos photos) {
        this.duels = duels;
        this.photos = photos;
    }

    public record NicknameRequest(String nickname) {}
    public record CheerRequest(String candidateId, String name, String photoId) {}
    public record StartRequest(Boolean confirm) {}
    public record TapDto(Double t, Integer n) {}
    public record SubmitRequest(List<TapDto> taps) {}

    @PostMapping
    public ResponseEntity<Map<String, Object>> create(@RequestBody NicknameRequest body,
                                                      HttpServletRequest req, HttpServletResponse res) {
        return ResponseEntity.status(HttpStatus.CREATED).body(duels.create(nickname(body), req, res));
    }

    @GetMapping("/{code}")
    public Map<String, Object> state(@PathVariable("code") String code, HttpServletRequest req) {
        return duels.state(valid(code), req);
    }

    @PostMapping("/{code}/players")
    public Map<String, Object> join(@PathVariable("code") String code, @RequestBody NicknameRequest body,
                                    HttpServletRequest req, HttpServletResponse res) {
        return duels.join(valid(code), nickname(body), req, res);
    }

    @PostMapping("/{code}/leave")
    public Map<String, Object> leave(@PathVariable("code") String code, HttpServletRequest req, HttpServletResponse res) {
        return duels.leave(valid(code), req, res);
    }

    @PostMapping("/{code}/cheer")
    public Map<String, Object> cheer(@PathVariable("code") String code, @RequestBody CheerRequest body, HttpServletRequest req) {
        return duels.cheer(valid(code), body.candidateId(), body.name(), body.photoId(), req);
    }

    @PostMapping("/{code}/start")
    public Map<String, Object> start(@PathVariable("code") String code, @RequestBody(required = false) StartRequest body,
                                     HttpServletRequest req) {
        return duels.start(valid(code), body != null && Boolean.TRUE.equals(body.confirm()), req);
    }

    @PostMapping("/{code}/ready")
    public Map<String, Object> ready(@PathVariable("code") String code, HttpServletRequest req) {
        return duels.ready(valid(code), req);
    }

    /** 내 기기에서 측정을 시작한다. 반응속도 신호 시각·숫자 배치는 이때만 내려 준다. */
    @PostMapping("/{code}/begin")
    public Map<String, Object> begin(@PathVariable("code") String code, HttpServletRequest req) {
        DuelRules.Params p = duels.begin(valid(code), req);
        return Map.of("signalMs", p.signalMs(), "layout", p.layout());
    }

    @PostMapping("/{code}/submit")
    public Map<String, Object> submit(@PathVariable("code") String code, @RequestBody SubmitRequest body, HttpServletRequest req) {
        if (body == null || body.taps() == null || body.taps().size() > DuelRules.MAX_TAPS) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_INPUT", "기록 형식이 올바르지 않아요.");
        }
        List<DuelRules.Tap> taps = body.taps().stream().map(t -> {
            if (t == null || t.t() == null) throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_INPUT", "기록 형식이 올바르지 않아요.");
            return new DuelRules.Tap(t.t(), t.n() == null ? 0 : t.n());
        }).toList();
        return duels.submit(valid(code), taps, req);
    }

    @PostMapping("/{code}/rematch")
    public Map<String, Object> rematch(@PathVariable("code") String code, HttpServletRequest req) {
        return duels.rematch(valid(code), req);
    }

    @PostMapping("/{code}/again")
    public Map<String, Object> again(@PathVariable("code") String code, HttpServletRequest req) {
        return duels.again(valid(code), req);
    }

    /** 메뉴 사진 후보 검색(B3). 결과는 사진 번호와 출처 사이트 이름뿐이다. */
    @GetMapping("/{code}/photos")
    public Map<String, Object> photos(@PathVariable("code") String code,
                                      @org.springframework.web.bind.annotation.RequestParam(name = "q", defaultValue = "") String q,
                                      HttpServletRequest req) {
        return duels.searchPhotos(valid(code), q, req);
    }

    /**
     * 고른 사진을 서버가 받아 전달한다(같은 출처라 CSP img-src 'self' 유지, 저장하지 않음).
     * "food.{menu_key}"는 저장소의 카탈로그 사진이라 공용 캐시를 허용한다.
     */
    @GetMapping("/photos/{id}")
    public org.springframework.http.ResponseEntity<byte[]> photo(@PathVariable("id") String id) {
        boolean catalog = id.matches("food\\.[a-z0-9-]{1,60}");
        if (!catalog && !id.matches("[A-Za-z0-9_-]{22}")) return org.springframework.http.ResponseEntity.notFound().build();
        org.springframework.http.CacheControl cache = catalog
                ? org.springframework.http.CacheControl.maxAge(java.time.Duration.ofDays(1)).cachePublic()
                : org.springframework.http.CacheControl.maxAge(java.time.Duration.ofHours(1)).cachePrivate();
        return photos.image(id)
                .map(img -> org.springframework.http.ResponseEntity.ok()
                        .contentType(org.springframework.http.MediaType.parseMediaType(img.contentType()))
                        .cacheControl(cache)
                        .body(img.bytes()))
                .orElseGet(() -> org.springframework.http.ResponseEntity.notFound().build());
    }

    private static String nickname(NicknameRequest body) {
        return body == null ? null : body.nickname();
    }

    private static String valid(String code) {
        if (!RoomCode.isValid(code)) throw DuelService.notFound();
        return code;
    }
}
