package com.todaymeokkit.domain;

import jakarta.persistence.*;
import java.time.Instant;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** 한 단계에서 한 자리의 현재 표. payload는 API 입력의 정규형 JSON. */
@Entity
@Table(name = "ballot")
public class Ballot {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "room_id", nullable = false)
    private Long roomId;

    @Column(name = "phase_id", nullable = false)
    private Long phaseId;

    @Column(name = "participant_id", nullable = false)
    private Long participantId;

    @Column(name = "submitted_at", nullable = false)
    private Instant submittedAt;

    @Column(name = "nickname_snapshot", nullable = false, length = 20)
    private String nicknameSnapshot;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false)
    private String payload;

    protected Ballot() {}

    public Ballot(Long roomId, Long phaseId, Participant participant, String payload, Instant now) {
        this.roomId = roomId;
        this.phaseId = phaseId;
        this.participantId = participant.getId();
        this.nicknameSnapshot = participant.getNickname();
        this.payload = payload;
        this.submittedAt = now;
    }

    public void revise(String payload, Instant now, String nickname) {
        this.payload = payload;
        this.submittedAt = now;
        this.nicknameSnapshot = nickname;
    }

    public Long getId() { return id; }
    public Long getRoomId() { return roomId; }
    public Long getPhaseId() { return phaseId; }
    public Long getParticipantId() { return participantId; }
    public Instant getSubmittedAt() { return submittedAt; }
    public String getNicknameSnapshot() { return nicknameSnapshot; }
    public String getPayload() { return payload; }
}
