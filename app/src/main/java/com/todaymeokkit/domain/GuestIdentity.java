package com.todaymeokkit.domain;

import jakarta.persistence.*;
import java.time.Instant;

/** 게스트 신원. 브라우저에는 원문 토큰, DB에는 SHA-256 해시만 저장 (명세 §3). */
@Entity
@Table(name = "guest_identity")
public class GuestIdentity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "token_hash", nullable = false, unique = true, columnDefinition = "binary(32)")
    private byte[] tokenHash;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "claimed_by")
    private Long claimedBy;

    protected GuestIdentity() {}

    public GuestIdentity(byte[] tokenHash, Instant expiresAt) {
        this.tokenHash = tokenHash;
        this.expiresAt = expiresAt;
    }

    public boolean usableAt(Instant now) {
        return claimedBy == null && expiresAt.isAfter(now);
    }

    public void extendUntil(Instant newExpiry) {
        if (newExpiry.isAfter(expiresAt)) expiresAt = newExpiry;
    }

    public Long getId() { return id; }
    public Instant getExpiresAt() { return expiresAt; }
    public Long getClaimedBy() { return claimedBy; }
}
