package com.todaymeokkit.duel;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 1분마다 오래된 배틀방을 지운다. 테스트에서는 app.scheduler.enabled=false로 끈다. */
@Component
@ConditionalOnProperty(name = "app.scheduler.enabled", havingValue = "true", matchIfMissing = true)
public class DuelSweeper {
    private final DuelStore store;

    public DuelSweeper(DuelStore store) {
        this.store = store;
    }

    @Scheduled(fixedDelay = 60_000)
    public void sweep() {
        store.sweep();
    }
}
