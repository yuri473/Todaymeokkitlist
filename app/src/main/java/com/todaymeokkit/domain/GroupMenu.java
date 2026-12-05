package com.todaymeokkit.domain;

import jakarta.persistence.*;
import java.io.Serializable;
import java.util.Objects;

/** 목록의 20칸. 칸마다 카탈로그 메뉴 하나, 같은 메뉴 중복 없음. */
@Entity
@Table(name = "group_menu")
@IdClass(GroupMenu.Key.class)
public class GroupMenu {
    public static class Key implements Serializable {
        private Long groupId;
        private short position;
        public Key() {}
        public Key(Long groupId, short position) { this.groupId = groupId; this.position = position; }
        @Override public boolean equals(Object o) { return o instanceof Key k && Objects.equals(groupId, k.groupId) && position == k.position; }
        @Override public int hashCode() { return Objects.hash(groupId, position); }
    }

    @Id @Column(name = "group_id") private Long groupId;
    @Id @Column(name = "position") private short position;
    @Column(name = "menu_id", nullable = false) private Long menuId;

    protected GroupMenu() {}

    public GroupMenu(Long groupId, int position, Long menuId) {
        this.groupId = groupId;
        this.position = (short) position;
        this.menuId = menuId;
    }

    public Long getGroupId() { return groupId; }
    public short getPosition() { return position; }
    public Long getMenuId() { return menuId; }
}
