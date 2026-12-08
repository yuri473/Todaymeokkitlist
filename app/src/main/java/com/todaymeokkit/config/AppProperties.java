package com.todaymeokkit.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** application.yml 의 app.* 기본값 (명세 §4, §6, §14). */
@ConfigurationProperties(prefix = "app")
public record AppProperties(Guest guest, Room room, Host host, Game game, RateLimit rateLimit) {
    public record Guest(int idleDays) {}
    public record Room(int idleHours, int minMembers, int maxMembers) {}
    public record Host(int heartbeatSeconds, int onlineWindowSeconds, int claimAfterSeconds) {}
    /** 응원 20초, 사다리 선택 20초, 5초 게임 예정 시각 여유 5초·전송 여유 2초, 연출 4초. */
    /** 방 만들기·입장 요청 제한: IP당 1분 횟수 (명세 §9 기본 20). 같은 공인 IP를 쓰는 시연 환경에서는 올릴 수 있다. */
    public record RateLimit(int createJoinPerMinute) {}
    public record Game(int supportSeconds, int ladderPickSeconds, int fiveSecondsLeadSeconds,
                       int recordGraceSeconds, int animationMs) {}
}
