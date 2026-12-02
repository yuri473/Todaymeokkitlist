package com.todaymeokkit.domain;

import jakarta.persistence.*;
import java.time.Instant;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** 3차 게임 한 경기. 응원·배정·결과는 4단계에서 채운다. */
@Entity
@Table(name = "room_game")
public class RoomGame {
    @Id
    @Column(name = "room_id")
    private Long roomId;

    @Column(name = "game_type", length = 20)
    private String gameType;

    /** 게임에 들어간 방 메뉴 ID 배열(JSON). */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false)
    private String candidates;

    @Column(name = "support_deadline", nullable = false)
    private Instant supportDeadline;

    @Column(name = "start_at")
    private Instant startAt;

    @Column(name = "play_deadline")
    private Instant playDeadline;

    @JdbcTypeCode(SqlTypes.JSON)
    private String result;

    protected RoomGame() {}

    public RoomGame(Long roomId, String candidatesJson, Instant supportDeadline) {
        this.roomId = roomId;
        this.candidates = candidatesJson;
        this.supportDeadline = supportDeadline;
    }

    public void assign(GameType type) { this.gameType = type.name(); }

    public void schedule(Instant startAt, Instant playDeadline) {
        this.startAt = startAt;
        this.playDeadline = playDeadline;
    }

    public void setResult(String resultJson) { this.result = resultJson; }

    public Long getRoomId() { return roomId; }
    public String getGameType() { return gameType; }
    public String getCandidates() { return candidates; }
    public Instant getSupportDeadline() { return supportDeadline; }
    public Instant getStartAt() { return startAt; }
    public Instant getPlayDeadline() { return playDeadline; }
    public String getResult() { return result; }
}
