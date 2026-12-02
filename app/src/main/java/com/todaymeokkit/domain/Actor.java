package com.todaymeokkit.domain;

/**
 * 요청한 사람의 신원. 로그인 계정이면 userId, 아니면 게스트 guestId.
 * 방 코드나 닉네임은 권한을 주지 않는다 (명세 §3).
 */
public record Actor(Long userId, Long guestId) {
    public static Actor guest(Long guestId) { return new Actor(null, guestId); }
    public static Actor user(Long userId) { return new Actor(userId, null); }
    public boolean isAnonymous() { return userId == null && guestId == null; }
}
