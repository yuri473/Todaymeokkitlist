package com.todaymeokkit.service;

import java.util.List;

/**
 * 방 상태 응답 (명세 §8 GET R). ID는 십진 문자열.
 * 다른 사람의 표 내용은 담지 않고 제출 여부·인원만 담는다. 내 표(myBallot)는 나에게만 보인다.
 */
public record RoomView(
        String code,
        String title,
        String state,
        int stateVersion,
        String serverTime,
        String phaseId,
        Phase phase,
        String phaseDueAt,
        int participantCount,
        int submittedCount,
        boolean hostOnline,
        String closeReason,
        Self self,
        List<Member> members,
        List<MenuItem> menus,
        /** 지금 단계에서 고를 수 있는 메뉴 ID (VETO·MAJORITY: 단계 후보, CHOOSE: 2차 생존, SUPPORT: 게임 후보). */
        List<String> candidateIds,
        /** 1차에서 내가 제안한 메뉴 (2차 '내가 고른 메뉴' 필터용). */
        List<String> mySuggestions,
        MyBallot myBallot,
        Decision decision) {

    public record Phase(String id, String kind, int attempt) {}

    public record Self(String participantId, String nickname, boolean host, boolean submitted, boolean canClaimHost) {}

    /** joinOrder: 입장 순서(1부터). 닉네임이 겹칠 때 화면에서 구분용. */
    public record Member(String id, String nickname, int joinOrder, boolean host, boolean online, boolean submitted) {}

    public record MenuItem(String id, String name, String nameEn, String category, String origin) {}

    public record MyBallot(List<String> menuIds, List<VetoItem> vetoes, String menuId) {}

    public record VetoItem(String menuId, String reason) {}

    public record Decision(String menuId, String name, String nameEn, String method) {}
}
