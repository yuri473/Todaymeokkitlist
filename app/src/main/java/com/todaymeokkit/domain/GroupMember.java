package com.todaymeokkit.domain;

import jakarta.persistence.*;
import java.io.Serializable;
import java.time.Instant;
import java.util.Objects;

@Entity
@Table(name = "group_member")
@IdClass(GroupMember.Key.class)
public class GroupMember {
    public static class Key implements Serializable {
        private Long groupId;
        private Long userId;
        public Key() {}
        public Key(Long groupId, Long userId) { this.groupId = groupId; this.userId = userId; }
        @Override public boolean equals(Object o) { return o instanceof Key k && Objects.equals(groupId, k.groupId) && Objects.equals(userId, k.userId); }
        @Override public int hashCode() { return Objects.hash(groupId, userId); }
    }

    @Id @Column(name = "group_id") private Long groupId;
    @Id @Column(name = "user_id") private Long userId;
    @Column(name = "joined_at", nullable = false) private Instant joinedAt;

    protected GroupMember() {}

    public GroupMember(Long groupId, Long userId, Instant now) {
        this.groupId = groupId;
        this.userId = userId;
        this.joinedAt = now;
    }

    public Long getGroupId() { return groupId; }
    public Long getUserId() { return userId; }
    public Instant getJoinedAt() { return joinedAt; }
}
