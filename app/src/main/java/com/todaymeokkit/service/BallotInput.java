package com.todaymeokkit.service;

import java.util.List;

/**
 * 표 입력 (명세 §8). 단계 종류에 맞는 필드만 쓴다.
 * SUGGEST: menus[{menuId} 또는 {customName, category}] 0–3개
 * VETO:    vetoes[{menuId, reason}] 0개 이상
 * MAJORITY: menuId (결선: 공동 최고 계열의 대표 메뉴)
 * METHOD:  method (REVOTE / RANDOM / END)
 * RETRY:   method (RETRY / END) — 최초 실패 후 재추천 여부 (§9.4)
 * REASONS: answers[{menuId, reasons[], strict[]}] — 배정된 질문 메뉴만, 0개도 가능 (§10.2)
 * RECOMMEND: recommendationIds 0개 이상
 */
public record BallotInput(List<MenuChoice> menus, List<VetoChoice> vetoes, String menuId,
        List<ReasonChoice> answers, List<String> recommendationIds, String method) {
    public BallotInput(List<MenuChoice> menus, List<VetoChoice> vetoes, String menuId) {
        this(menus, vetoes, menuId, null, null, null);
    }
    public record MenuChoice(String menuId, String customName, String category) {}
    public record VetoChoice(String menuId, String reason) {}
    public record ReasonChoice(String menuId, List<String> reasons, List<String> strict) {}
}
