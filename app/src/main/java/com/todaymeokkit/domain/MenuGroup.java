package com.todaymeokkit.domain;

import jakarta.persistence.*;

/** 계정의 메뉴 목록(모임). 소유자만 목록을 바꾸고, 멤버는 이 목록으로 새 방을 만들 수 있다. */
@Entity
@Table(name = "menu_group")
public class MenuGroup {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "owner_id", nullable = false)
    private Long ownerId;

    @Column(nullable = false, length = 40)
    private String name;

    /** 초대 토큰의 SHA-256. 재발급하면 이전 토큰은 즉시 무효. */
    @Column(name = "invite_hash", unique = true, columnDefinition = "binary(32)")
    private byte[] inviteHash;

    protected MenuGroup() {}

    public MenuGroup(Long ownerId, String name) {
        this.ownerId = ownerId;
        this.name = name;
    }

    public boolean isOwner(Long userId) { return ownerId.equals(userId); }
    public void rotateInvite(byte[] hash) { this.inviteHash = hash; }

    public Long getId() { return id; }
    public Long getOwnerId() { return ownerId; }
    public String getName() { return name; }
}
