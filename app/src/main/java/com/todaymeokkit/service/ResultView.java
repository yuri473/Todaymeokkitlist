package com.todaymeokkit.service;

import java.util.List;
import java.util.Map;

/**
 * 결과 (명세 §8 GET R/result). 당시 참여자에게만 제공한다.
 * 2차 제외 이유의 닉네임은 참여자 전용이며 CSV에는 담지 않는다.
 */
public record ResultView(
        String state,
        String closeReason,
        Decision decision,
        Suggest suggest,
        Veto veto,
        Majority majority) {

    public record Decision(String menuId, String name, String nameEn, String method, String gameType) {}

    public record MenuRef(String id, String name, String nameEn) {}

    /** 1차: 후보에 오른 메뉴와 제안 인원. */
    public record Suggest(int submitted, int members, List<Counted> candidates) {}

    public record Counted(String id, String name, String nameEn, int count) {}

    public record Veto(int submitted, int members, List<MenuRef> survivors, List<Excluded> excluded) {}

    public record Excluded(String id, String name, String nameEn, Map<String, ReasonGroup> reasons) {}

    public record ReasonGroup(int count, List<String> nicknames) {}

    public record Majority(int submitted, int members, List<Counted> counts, List<String> winners) {}
}
