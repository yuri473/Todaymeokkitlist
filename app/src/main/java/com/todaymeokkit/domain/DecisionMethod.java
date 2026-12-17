package com.todaymeokkit.domain;

/** room_decision.method */
public enum DecisionMethod {
    VETO_SINGLE,        // 최초 판정: 최고 계열 하나, 유효 세부 메뉴 하나 (그 메뉴로 결정)
    FAMILY,             // 최초 판정: 최고 계열 하나, 유효 세부 메뉴 여럿 (계열로 결정, 명세 §9.2-5)
    TIE_RANDOM,         // 계열 동점 → 방식 투표 '랜덤' → 균등 룰렛 (§9.3)
    RUNOFF_RANDOM,      // 계열 동점 → 결선 재동점 → 균등 룰렛 (§9.3)
    MAJORITY,           // 결선 단독 1위
    GAME,               // 이전 버전: 3차 게임 (기존 기록 호환)
    MAJORITY_TIE_GAME   // 이전 버전: 다수결 공동 1위 → 게임 (기존 기록 호환)
}
