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
        Decision decision,
        /** 3차 게임 진행 상태. 게임 단계가 아니면 null. */
        Game game,
        /** 대기실에서 고른 메뉴 목록(모임). 없으면 null. */
        String groupId, boolean runoffDone, List<ReasonQuestion> reasonQuestions, List<String> pastExcludedIds) {

    public record Phase(String id, String kind, int attempt) {}

    public record Self(String participantId, String nickname, boolean host, boolean submitted, boolean canClaimHost) {}

    /** joinOrder: 입장 순서(1부터). 닉네임이 겹칠 때 화면에서 구분용. */
    public record Member(String id, String nickname, int joinOrder, boolean host, boolean online, boolean submitted) {}

    /**
     * category: 기존 5분류(과거 기록·CSV 호환). displayCategory·slot: 기본 그리드 카드의 대분류 탭과 칸(1부터),
     * 펼치기 후보는 slot 없이 family·expandOrder만. 그리드 밖 메뉴(CSV·모임·검색·직접 추가)는 셋 다 null.
     */
    public record MenuItem(String id, String name, String nameEn, String category, String origin,
                           String displayCategory, Integer slot, String family, Integer expandOrder) {}

    public record MyBallot(List<String> menuIds, List<VetoItem> vetoes, String menuId) {}

    public record ReasonQuestion(String menuId, String name, String nameEn, boolean positive, List<String> tags) {}

    public record VetoItem(String menuId, String reason) {}

    public record Decision(String menuId, String name, String nameEn, String method) {}

    /**
     * 게임 화면 데이터. 공개 시점 (명세 §6, §8):
     * type·supports는 응원 마감 뒤, ladder.rungs·bottoms는 출발 선택 뒤, winner·reveal은 GAME_REVEAL부터.
     */
    public record Game(
            String type,
            String supportDeadline,
            int supporterCount,
            String mySupport,
            java.util.Map<String, Integer> supports,
            LadderView ladder,
            int readyCount,
            boolean myReady,
            boolean canPlay,
            boolean hasRecord,
            int playerCount,
            int recordedCount,
            String startAt,
            String playDeadline,
            Reveal reveal) {}

    /** slots: 출발/도착 칸 수. levels·rungs·bottoms·start·end는 공개 시점에만 채운다. */
    public record LadderView(int slots, Integer levels, List<String> bottoms, List<List<Integer>> rungs,
                             Integer start, Integer end) {}

    public record Reveal(String via, String winnerId, String revealAt, List<Slice> wheel, FiveView five) {}

    public record Slice(String menuId, int weight) {}

    public record FiveView(String outcome, List<Team> teams) {}

    public record Team(String menuId, Long avgErrorMs, int validCount, List<Player> players) {}

    public record Player(String nickname, Integer errorMs) {}
}
