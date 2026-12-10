package com.todaymeokkit.domain;

import jakarta.persistence.*;
import java.time.Instant;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** 표를 한 번씩 확정하는 단계(SUGGEST/VETO/MAJORITY)의 한 차수. */
@Entity
@Table(name = "room_phase")
public class RoomPhase {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "room_id", nullable = false)
    private Long roomId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "enum('SUGGEST','VETO','MAJORITY','REASONS','RECOMMEND')")
    private PhaseKind kind;

    @Column(nullable = false)
    private int attempt;

    @Column(name = "opened_at", nullable = false)
    private Instant openedAt;

    @Column(name = "closed_at")
    private Instant closedAt;

    /** 방 메뉴 ID 순서 배열(JSON). */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false)
    private String candidates;

    @JdbcTypeCode(SqlTypes.JSON)
    private String outcome;

    protected RoomPhase() {}

    public RoomPhase(Long roomId, PhaseKind kind, int attempt, String candidatesJson, Instant now) {
        this.roomId = roomId;
        this.kind = kind;
        this.attempt = attempt;
        this.candidates = candidatesJson;
        this.openedAt = now;
    }

    public boolean isOpen() { return closedAt == null; }

    public void close(String outcomeJson, Instant now) {
        this.outcome = outcomeJson;
        this.closedAt = now;
    }

    public Long getId() { return id; }
    public Long getRoomId() { return roomId; }
    public PhaseKind getKind() { return kind; }
    public int getAttempt() { return attempt; }
    public Instant getOpenedAt() { return openedAt; }
    public Instant getClosedAt() { return closedAt; }
    public String getCandidates() { return candidates; }
    public String getOutcome() { return outcome; }
}
