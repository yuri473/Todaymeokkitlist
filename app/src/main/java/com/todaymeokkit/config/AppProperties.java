package com.todaymeokkit.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** application.yml 의 app.* 기본값 (명세 §4, §6, §14). */
@ConfigurationProperties(prefix = "app")
public record AppProperties(Guest guest, Room room, Host host, Game game) {
    public record Guest(int idleDays) {}
    public record Room(int idleHours, int minMembers, int maxMembers) {}
    public record Host(int heartbeatSeconds, int onlineWindowSeconds, int claimAfterSeconds) {}
    /** 응원 20초, 사다리 선택 20초, 5초 게임 예정 시각 여유 5초·전송 여유 2초, 연출 4초. */
    public record Game(int supportSeconds, int ladderPickSeconds, int fiveSecondsLeadSeconds,
                       int recordGraceSeconds, int animationMs) {}
}
