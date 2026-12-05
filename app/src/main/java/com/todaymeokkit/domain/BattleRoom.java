package com.todaymeokkit.domain;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "battle_room")
public class BattleRoom {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 16, columnDefinition = "char(16)")
    private String code;

    @Column(name = "group_id")
    private Long groupId;

    @Column(nullable = false, length = 40)
    private String title;

    @Column(name = "host_participant_id")
    private Long hostParticipantId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private RoomState state;

    @Column(name = "state_version", nullable = false)
    private int stateVersion;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "last_activity_at", nullable = false)
    private Instant lastActivityAt;

    @Column(name = "phase_due_at")
    private Instant phaseDueAt;

    @Column(name = "closed_at")
    private Instant closedAt;

    @Column(name = "close_reason", length = 24)
    private String closeReason;

    protected BattleRoom() {}

    public BattleRoom(String code, String title, Instant now) {
        this.code = code;
        this.title = title;
        this.state = RoomState.LOBBY;
        this.createdAt = now;
        this.lastActivityAt = now;
    }

    /** 성공한 진행 행동에서만 호출한다. 조회·폴링·heartbeat는 호출하지 않는다 (명세 §4). */
    public void touchActivity(Instant now) {
        this.lastActivityAt = now;
    }

    public void changeState(RoomState next) {
        this.state = next;
        this.stateVersion++;
    }

    /** 참여자 구성 등 화면에 보이는 상태가 바뀌었음을 알린다. */
    public void changeVersion() {
        this.stateVersion++;
    }

    public void assignHost(Long participantId) {
        this.hostParticipantId = participantId;
        this.stateVersion++;
    }

    /** 계정 가져오기로 방장 자리가 바뀔 때. 활동 시각은 건드리지 않는다. */
    public void moveHostTo(Long participantId) {
        this.hostParticipantId = participantId;
        this.stateVersion++;
    }

    /** 대기실에서 메뉴 목록(모임) 선택/해제. */
    public void useGroup(Long groupId) {
        this.groupId = groupId;
        this.stateVersion++;
    }

    public void rename(String title) {
        this.title = title;
        this.stateVersion++;
    }

    /** 종료. 이미 마친 단계 결과는 그대로 둔다. */
    public void close(CloseReason reason, Instant now) {
        this.state = RoomState.CLOSED;
        this.closeReason = reason.name();
        this.closedAt = now;
        this.phaseDueAt = null;
        this.stateVersion++;
    }

    public void setPhaseDueAt(Instant dueAt) {
        this.phaseDueAt = dueAt;
    }

    public boolean isHost(Participant p) {
        return p != null && p.getId().equals(hostParticipantId);
    }

    public Long getId() { return id; }
    public String getCode() { return code; }
    public Long getGroupId() { return groupId; }
    public String getTitle() { return title; }
    public Long getHostParticipantId() { return hostParticipantId; }
    public RoomState getState() { return state; }
    public int getStateVersion() { return stateVersion; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getLastActivityAt() { return lastActivityAt; }
    public Instant getPhaseDueAt() { return phaseDueAt; }
    public Instant getClosedAt() { return closedAt; }
    public String getCloseReason() { return closeReason; }
}
