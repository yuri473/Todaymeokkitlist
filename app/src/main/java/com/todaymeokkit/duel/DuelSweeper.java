package com.todaymeokkit.duel;

import com.todaymeokkit.duel.photo.DuelPhotos;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 1분마다 오래된 배틀방을 지운다. 테스트에서는 app.scheduler.enabled=false로 끈다. */
@Component
@ConditionalOnProperty(name = "app.scheduler.enabled", havingValue = "true", matchIfMissing = true)
public class DuelSweeper {
    private final DuelStore store;
    private final DuelPhotos photos;

    public DuelSweeper(DuelStore store, DuelPhotos photos) {
        this.store = store;
        this.photos = photos;
    }

    @Scheduled(fixedDelay = 60_000)
    public void sweep() {
        store.sweep();
        photos.keep(store.photoIds()); // 방에서 쓰는 사진은 남기고 나머지 검색 결과는 만료
        photos.sweep();
    }
}
