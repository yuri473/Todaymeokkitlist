package com.todaymeokkit.domain;

import jakarta.persistence.*;
import java.io.Serializable;
import java.time.Instant;
import java.util.Objects;

/** 3차 게임 응원·준비·기록. 한 자리당 한 행 (최초 응원이 확정). */
@Entity
@Table(name = "game_player")
@IdClass(GamePlayer.Key.class)
public class GamePlayer {
    public static class Key implements Serializable {
        private Long roomId;
        private Long participantId;
        public Key() {}
        public Key(Long roomId, Long participantId) { this.roomId = roomId; this.participantId = participantId; }
        @Override public boolean equals(Object o) {
            return o instanceof Key k && Objects.equals(roomId, k.roomId) && Objects.equals(participantId, k.participantId);
        }
        @Override public int hashCode() { return Objects.hash(roomId, participantId); }
    }

    @Id @Column(name = "room_id") private Long roomId;
    @Id @Column(name = "participant_id") private Long participantId;

    @Column(name = "room_menu_id", nullable = false) private Long roomMenuId;
    @Column(name = "selected_at", nullable = false) private Instant selectedAt;
    @Column(name = "ready_at") private Instant readyAt;
    /** 5초 게임 시작 시 고정한 플레이 슬롯. */
    @Column(name = "counted_slot", nullable = false) private boolean countedSlot;
    @Column(name = "elapsed_ms") private Integer elapsedMs;
    @Column(name = "recorded_at") private Instant recordedAt;

    protected GamePlayer() {}

    public GamePlayer(Long roomId, Long participantId, Long roomMenuId, Instant now) {
        this.roomId = roomId;
        this.participantId = participantId;
        this.roomMenuId = roomMenuId;
        this.selectedAt = now;
    }

    public void ready(Instant now) { if (readyAt == null) readyAt = now; }
    public void fixSlot() { this.countedSlot = true; }
    public void record(int elapsedMs, Instant now) { this.elapsedMs = elapsedMs; this.recordedAt = now; }

    public Long getRoomId() { return roomId; }
    public Long getParticipantId() { return participantId; }
    public Long getRoomMenuId() { return roomMenuId; }
    public Instant getSelectedAt() { return selectedAt; }
    public Instant getReadyAt() { return readyAt; }
    public boolean isCountedSlot() { return countedSlot; }
    public Integer getElapsedMs() { return elapsedMs; }
    public Instant getRecordedAt() { return recordedAt; }
}
