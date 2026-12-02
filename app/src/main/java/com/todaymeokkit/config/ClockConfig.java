package com.todaymeokkit.config;

import java.time.Clock;
import java.time.Duration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 서버 시각은 주입된 Clock으로만 읽는다. 테스트에서 고정/이동 시계로 교체한다. (명세 §3)
 * 밀리초 단위로 맞춰 API의 ISO 8601 시각이 모든 브라우저(구형 Safari 포함)에서 파싱되게 한다.
 */
@Configuration
public class ClockConfig {
    @Bean
    public Clock clock() {
        return Clock.tick(Clock.systemUTC(), Duration.ofMillis(1));
    }
}
