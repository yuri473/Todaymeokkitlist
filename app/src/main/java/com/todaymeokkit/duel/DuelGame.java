package com.todaymeokkit.duel;

/**
 * 메뉴 배틀 실력 종목 4종 (design/b-screens/README.md D1). 참가자별 기회는 종목당 1회.
 * 점수는 정수이고 작을수록 좋다. 단위가 정수라서 화면에 같은 값으로 보이면 판정도 같다(D7).
 */
public enum DuelGame {
    /** 시간 표시 없이 5초에 멈춤. 점수 = |멈춘 시각 − 5000| (ms). 제한 10초. */
    FIVE_SECONDS(10_000, Unit.MS),
    /** 2~6초 사이 신호 뒤 터치. 점수 = 반응 시간(ms). 0.5초 뒤 신호 전 터치는 실격, 신호 뒤 2초 넘으면 무기록. */
    REACTION(8_000, Unit.MS),
    /** 편도 1초 왕복 막대를 가운데에 멈춤. 점수 = 전체 이동 거리 대비 중앙 오차(0.01% 단위). 제한 10초. */
    TIMING(10_000, Unit.BASIS_POINT),
    /** 3×3의 1~9를 순서대로. 점수 = 완료 시각 + 오입력 × 500ms. 제한 15초. */
    NUMBERS(15_000, Unit.MS);

    public enum Unit { MS, BASIS_POINT }

    private final int limitMs;
    private final Unit unit;

    DuelGame(int limitMs, Unit unit) {
        this.limitMs = limitMs;
        this.unit = unit;
    }

    /** 이 종목에서 가능한 가장 늦은 입력 시각(시작 기준 ms). */
    public int limitMs() { return limitMs; }

    public Unit unit() { return unit; }
}
