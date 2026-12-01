package com.todaymeokkit.config;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** 서버 시각은 주입된 Clock으로만 읽는다. 테스트에서 고정/이동 시계로 교체한다. (명세 §3) */
@Configuration
public class ClockConfig {
    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }
}
