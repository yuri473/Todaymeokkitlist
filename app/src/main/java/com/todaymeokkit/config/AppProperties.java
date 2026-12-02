package com.todaymeokkit.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** application.yml 의 app.* 기본값 (명세 §4, §14). */
@ConfigurationProperties(prefix = "app")
public record AppProperties(Guest guest, Room room, Host host) {
    public record Guest(int idleDays) {}
    public record Room(int idleHours, int minMembers, int maxMembers) {}
    public record Host(int heartbeatSeconds, int onlineWindowSeconds, int claimAfterSeconds) {}
}
