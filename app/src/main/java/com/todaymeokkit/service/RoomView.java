package com.todaymeokkit.service;

import java.util.List;

/**
 * 방 상태 응답 (명세 §8 GET R). ID는 십진 문자열.
 * 개인 표 내부 데이터는 담지 않는다.
 */
public record RoomView(
        String code,
        String title,
        String state,
        int stateVersion,
        String serverTime,
        String phaseId,
        String phaseDueAt,
        int participantCount,
        int submittedCount,
        boolean hostOnline,
        Self self,
        List<Member> members,
        List<MenuItem> menus) {

    public record Self(String participantId, String nickname, boolean host, boolean submitted, boolean canClaimHost) {}

    /** joinOrder: 입장 순서(1부터). 닉네임이 겹칠 때 화면에서 구분용. */
    public record Member(String id, String nickname, int joinOrder, boolean host, boolean online, boolean submitted) {}

    public record MenuItem(String id, String name, String nameEn, String category) {}
}
