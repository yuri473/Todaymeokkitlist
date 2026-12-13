package com.todaymeokkit.domain;

/** room_menu.origin */
public enum MenuOrigin {
    DEFAULT, GROUP, CSV, CATALOG, CUSTOM,
    /** 모임의 직전 완료 방 상위 최대 3개 (명세 §8). 이름·분류는 그 방 행의 스냅샷. */
    RECENT
}
