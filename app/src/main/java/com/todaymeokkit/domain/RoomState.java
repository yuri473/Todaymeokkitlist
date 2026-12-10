package com.todaymeokkit.domain;

/** 방 상태 (명세 §4). 전이 규칙은 Service 계층에서 구현한다. */
public enum RoomState {
    LOBBY,
    SUGGEST,
    NO_SUGGESTIONS,
    VETO,
    CHOOSE,
    FAILED,
    REASONS,
    RECOMMEND,
    MAJORITY,
    SUPPORT,
    LADDER_PICK,
    SKILL_READY,
    SKILL_PLAY,
    GAME_REVEAL,
    CLOSED
}
