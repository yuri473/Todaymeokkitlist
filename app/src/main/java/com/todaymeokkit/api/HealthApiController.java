package com.todaymeokkit.api;

import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** 골격 확인용. 클라이언트 시계 보정에 쓰는 serverTime 형식(ISO 8601 UTC) 예시. */
@RestController
public class HealthApiController {
    private final Clock clock;

    public HealthApiController(Clock clock) {
        this.clock = clock;
    }

    @GetMapping("/api/rooms/_ping")
    public Map<String, String> ping() {
        return Map.of("serverTime", Instant.now(clock).toString());
    }
}
