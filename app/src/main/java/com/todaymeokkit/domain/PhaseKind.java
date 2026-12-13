package com.todaymeokkit.domain;

/** 표를 한 번씩 확정하는 단계 (room_phase.kind). */
public enum PhaseKind {
    SUGGEST, VETO, MAJORITY, REASONS, RECOMMEND,
    /** 최초 계열 동점의 결정 방식 투표 (명세 §9.3). MAJORITY는 그 뒤의 결선. */
    METHOD,
    /** 최초 실패 후 재추천 여부 전원 투표 (명세 §9.4). RETRY / END, 30초. */
    RETRY
}
