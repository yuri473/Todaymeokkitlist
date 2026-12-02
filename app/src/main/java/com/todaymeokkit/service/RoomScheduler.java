package com.todaymeokkit.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 1초 스케줄러 (명세 §7). 테스트에서는 app.scheduler.enabled=false로 끄고 시계를 직접 움직인다. */
@Component
@ConditionalOnProperty(name = "app.scheduler.enabled", havingValue = "true", matchIfMissing = true)
public class RoomScheduler {
    private static final Logger log = LoggerFactory.getLogger(RoomScheduler.class);
    private final RoomTimerService timers;

    public RoomScheduler(RoomTimerService timers) {
        this.timers = timers;
    }

    @Scheduled(fixedDelay = 1000)
    public void tick() {
        for (String code : timers.idleCodes()) {
            try {
                timers.applyDue(code);
            } catch (RuntimeException e) {
                log.warn("timer tick failed code={}", code, e);
            }
        }
    }
}
