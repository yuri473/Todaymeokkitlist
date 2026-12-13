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

    public DuelApiController(DuelService duels) {
        this.duels = duels;
    }

    public record NicknameRequest(String nickname) {}
    public record CheerRequest(String candidateId, String name) {}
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
        return duels.cheer(valid(code), body.candidateId(), body.name(), req);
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

    private static String nickname(NicknameRequest body) {
        return body == null ? null : body.nickname();
    }

    private static String valid(String code) {
        if (!RoomCode.isValid(code)) throw DuelService.notFound();
        return code;
    }
}
