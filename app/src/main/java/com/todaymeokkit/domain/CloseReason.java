package com.todaymeokkit.domain;

/** battle_room.close_reason */
public enum CloseReason {
    DECIDED,         // 최종 메뉴 결정
    NO_SUGGESTIONS,  // 빈 제안 후 방장이 종료
    ALL_VETOED,      // 2차에서 전부 탈락
    RECOMMENDED,
    RECOMMENDATION_FAILED,
    TIE_ENDED,       // 공동 최고 메뉴를 남긴 채 종료
    IDLE_TIMEOUT     // 24시간 활동 없음
}
