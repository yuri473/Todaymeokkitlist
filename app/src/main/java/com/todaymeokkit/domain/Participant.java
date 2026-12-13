package com.todaymeokkit.domain;

import jakarta.persistence.*;
import java.time.Instant;

/** 방 참여 자리. user_id와 guest_id 중 정확히 하나만 가진다. merged_into가 null이면 활성 자리. */
@Entity
@Table(name = "participant")
public class Participant {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "room_id", nullable = false)
    private Long roomId;

    @Column(name = "user_id")
    private Long userId;

    @Column(name = "guest_id")
    private Long guestId;

    @Column(name = "merged_into")
    private Long mergedInto;

    @Column(nullable = false, length = 20)
    private String nickname;

    @Column(name = "joined_at", nullable = false)
    private Instant joinedAt;

    /** 마지막 접속 증거(heartbeat). 방 활동 시각과는 별개다. */
    @Column(name = "last_seen_at", nullable = false)
    private Instant lastSeenAt;

    /** 내 기록에서 숨긴 시각 (본인 목록·캘린더·개인 CSV에만 적용). */
    @Column(name = "hidden_at")
    private Instant hiddenAt;

    protected Participant() {}

    public static Participant forActor(Long roomId, Actor actor, String nickname, Instant now) {
        Participant p = new Participant();
        p.roomId = roomId;
        p.userId = actor.userId();
        p.guestId = actor.userId() == null ? actor.guestId() : null;
        p.nickname = nickname;
        p.joinedAt = now;
        p.lastSeenAt = now;
        return p;
    }

    public boolean isActive() { return mergedInto == null; }

    /** 집계 대표 자리 ID: 합쳐진 자리는 대표 자리로 센다. */
    public Long representativeId() { return mergedInto != null ? mergedInto : id; }

    /** 같은 방에 계정 자리가 없을 때: 게스트 자리의 신원을 계정으로 바꾼다. */
    public void convertToUser(Long userId) {
        this.userId = userId;
        this.guestId = null;
    }

    /** 같은 방에 계정 자리가 있을 때: 게스트 자리를 비활성화하고 계정 자리로 대표시킨다. */
    public void mergeInto(Long representativeId) {
        this.mergedInto = representativeId;
    }

    public boolean isOnline(Instant now, int windowSeconds) {
        return !lastSeenAt.isBefore(now.minusSeconds(windowSeconds));
    }

    public void seen(Instant now) {
        if (now.isAfter(lastSeenAt)) lastSeenAt = now;
    }

    public void hide(Instant now) { if (hiddenAt == null) hiddenAt = now; }
    public void unhide() { hiddenAt = null; }
    public boolean isHidden() { return hiddenAt != null; }

    public Long getId() { return id; }
    public Long getRoomId() { return roomId; }
    public Long getUserId() { return userId; }
    public Long getGuestId() { return guestId; }
    public Long getMergedInto() { return mergedInto; }
    public String getNickname() { return nickname; }
    public Instant getJoinedAt() { return joinedAt; }
    public Instant getLastSeenAt() { return lastSeenAt; }
}
