package com.todaymeokkit.api.dto;

/** 게임 API 입력. */
public final class GameRequests {
    private GameRequests() {}

    public record Support(String menuId) {}

    /** 사다리 출발 번호, 1부터. */
    public record LadderPick(Integer slot) {}

    /** 5초 맞추기: 각 기기에서 잰 경과 밀리초. */
    public record Record(Integer elapsedMs) {}
}
