package com.todaymeokkit.domain;

/** room_decision.method */
public enum DecisionMethod {
    VETO_SINGLE,        // 2차 후 하나만 생존
    MAJORITY,           // 다수결 단독 1위
    GAME,               // 3차 게임
    MAJORITY_TIE_GAME   // 다수결 공동 1위 → 게임
}
