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
        String groupId, boolean runoffDone, List<ReasonQuestion> reasonQuestions, List<String> pastExcludedIds,
        /** 최초 판정의 공동 최고 계열 (방식 투표·결선·룰렛·공동 종료 화면용). 없으면 빈 목록. */
        List<TiedFamily> tiedFamilies,
        /** 재추천 그룹 (RECOMMEND 단계와 그 뒤 결과). 없으면 null. */
        Recommendation recommendation) {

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

    /** answers: 이유 단계에서 내가 고른 이유 (이전 선택 복원용). */
    public record MyBallot(List<String> menuIds, List<VetoItem> vetoes, String menuId, String method,
                           List<ReasonAnswer> answers) {
        public MyBallot(List<String> menuIds, List<VetoItem> vetoes, String menuId) {
            this(menuIds, vetoes, menuId, null, null);
        }
        public MyBallot(List<String> menuIds, List<VetoItem> vetoes, String menuId, String method) {
            this(menuIds, vetoes, menuId, method, null);
        }
    }

    public record ReasonAnswer(String menuId, List<String> reasons, List<String> strict) {}

    /**
     * 공동 최고 계열. id는 계열을 가리키는 대표 방 메뉴(결선 표·룰렛 칸의 값), menuIds는 유효 세부 메뉴.
     * 이름은 유효 세부 메뉴가 여럿이면 계열명, 하나면 그 메뉴명 (명세 §9.2-5).
     * support/dislike/net은 계열 지지 U, 계열 불호 B, F = U − B.
     */
    public record TiedFamily(String id, String name, String nameEn, List<String> menuIds,
                             int support, int dislike, int net) {}

    /**
     * 내게 배정된 이유 질문 (명세 §10.2, U09). opinion: PROPOSAL / DISLIKE / EXCLUDE.
     * options는 표시 순서 그대로다. 태그·점수는 보내지 않는다.
     */
    public record ReasonQuestion(String menuId, String name, String nameEn, String opinion, List<ReasonChoice> options) {}

    /** strictLabel: 절대 제외에서 이 이유를 고르면 나타나는 추가 체크 문구. 없으면 null. */
    public record ReasonChoice(String reasonId, String label, String labelEn, String strictLabel, String strictLabelEn) {}

    /**
     * 재추천 결과 (U10). 그룹마다 문장형 제목·설명과 카드 최대 3개.
     * title·explanation은 계산 시점의 한국어 문구, 영어 화면은 kind·tag·근거 이름(tagName/tagNameEn)으로 만든다.
     * unconfirmed: 강한 회피 특징 중 이 메뉴에서 확인되지 않은 특징의 이름 (카드의 "확인 필요" 표시).
     */
    public record Recommendation(List<RecommendGroup> groups) {}
    public record RecommendGroup(String kind, String tag, String tagName, String tagNameEn, String title,
                                 String explanation, List<RecommendCard> cards) {}
    public record RecommendCard(String menuId, List<String> unconfirmed, List<String> unconfirmedEn) {}

    public record VetoItem(String menuId, String reason) {}

    /** 결정. 계열로 결정되면 name은 계열명이고 menuIds에 유효 세부 메뉴가 모두 들어간다. */
    public record Decision(String menuId, String name, String nameEn, String method, List<String> menuIds) {}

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
