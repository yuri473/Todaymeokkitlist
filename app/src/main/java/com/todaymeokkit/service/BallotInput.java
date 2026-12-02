package com.todaymeokkit.service;

import java.util.List;

/**
 * 표 입력 (명세 §8). 단계 종류에 맞는 필드만 쓴다.
 * SUGGEST: menus[{menuId} 또는 {customName, category}] 0–3개
 * VETO:    vetoes[{menuId, reason}] 0개 이상
 * MAJORITY: menuId
 */
public record BallotInput(List<MenuChoice> menus, List<VetoChoice> vetoes, String menuId) {
    public record MenuChoice(String menuId, String customName, String category) {}
    public record VetoChoice(String menuId, String reason) {}
}
