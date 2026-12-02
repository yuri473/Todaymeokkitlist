package com.todaymeokkit.domain;

import jakarta.persistence.*;
import java.time.Instant;

/** 최종 결정된 메뉴. 방당 하나. */
@Entity
@Table(name = "room_decision")
public class RoomDecision {
    @Id
    @Column(name = "room_id")
    private Long roomId;

    @Column(name = "room_menu_id", nullable = false)
    private Long roomMenuId;

    @Column(nullable = false, length = 24)
    private String method;

    @Column(name = "decided_at", nullable = false)
    private Instant decidedAt;

    protected RoomDecision() {}

    public RoomDecision(Long roomId, Long roomMenuId, String method, Instant now) {
        this.roomId = roomId;
        this.roomMenuId = roomMenuId;
        this.method = method;
        this.decidedAt = now;
    }

    public Long getRoomId() { return roomId; }
    public Long getRoomMenuId() { return roomMenuId; }
    public String getMethod() { return method; }
    public Instant getDecidedAt() { return decidedAt; }
}
