package com.todaymeokkit.service;

import java.util.List;
import java.util.Map;

/**
 * 결과 (명세 §8 GET R/result). 당시 참여자에게만 제공한다.
 * 의견은 집계 인원만 제공한다.
 */
public record ResultView(
        String state,
        String closeReason,
        Decision decision,
        Suggest suggest,
        Veto veto,
        Majority majority,
        Game game, Majority recommendation,
        /** 통합 결과 (유형·방식·항목). 결과 화면·기록·CSV와 같은 원천 (RoomResults). 진행 중이면 null. */
        RoomResults.Summary result) {

    /** 3차 게임 요약: 종류, 실제 결정 방식, 응원 수, 5초 기록(닉네임별 오차·팀 평균), 사다리 출발/도착. */
    public record Game(String type, String via, List<Counted> supports, String fiveOutcome,
                       List<Team> teams, Integer ladderStart, Integer ladderSlots) {}

    public record Team(String menuId, String name, String nameEn, Long avgErrorMs, int validCount,
                       List<Player> players) {}

    public record Player(String nickname, Integer errorMs) {}

    /** 결정. 계열로 결정되면 name은 계열명이고 menuIds에 유효 세부 메뉴가 모두 들어간다 (명세 §9.2-5). */
    public record Decision(String menuId, String name, String nameEn, String method, String gameType,
                           List<String> menuIds) {}

    public record MenuRef(String id, String name, String nameEn) {}

    /** 1차: 후보에 오른 메뉴와 제안 인원. */
    public record Suggest(int submitted, int members, List<Counted> candidates) {}

    public record Counted(String id, String name, String nameEn, int count) {}

    public record Veto(int submitted, int members, List<MenuRef> survivors, List<Excluded> excluded) {}

    public record Excluded(String id, String name, String nameEn, Map<String, ReasonGroup> reasons) {}

    public record ReasonGroup(int count, List<String> nicknames) {}

    public record Majority(int submitted, int members, List<Counted> counts, List<String> winners) {}
}
