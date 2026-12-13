package com.todaymeokkit.duel;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.OptionalLong;
import java.util.Set;

/**
 * 메뉴 배틀 채점·판정 (순수 함수, design/b-screens/README.md D1·D6).
 * 클라이언트는 시작 기준 입력 시각만 보내고 점수는 서버가 이 규칙으로 다시 계산한다.
 * 화면용 같은 규칙이 static/js/duel-core.js에 있고, 두 구현은 test/resources/duel-cases.json을 함께 통과한다.
 */
public final class DuelRules {
    public static final int FIVE_TARGET_MS = 5_000;
    public static final int REACTION_IGNORE_MS = 500;
    public static final int SIGNAL_MIN_MS = 2_000;
    public static final int SIGNAL_MAX_MS = 6_000;
    public static final int REACTION_WINDOW_MS = 2_000;
    public static final int TIMING_ONE_WAY_MS = 1_000;
    public static final int MISS_PENALTY_MS = 500;
    public static final int MAX_TAPS = 60;

    /** 시작 기준 입력 시각 t(ms, 소수 허용)와 누른 숫자 n(숫자 종목만, 나머지는 0). */
    public record Tap(double t, int n) {}

    /** 서버가 정해 모든 참가자에게 같게 주는 값: 반응속도 신호 시각, 숫자 배치(칸 순서대로 1~9). */
    public record Params(int signalMs, List<Integer> layout) {}

    /** 한 참가자의 결과. score가 null이면 무기록. */
    public record Entry(String playerId, String candidateId, Long score) {}

    public enum Outcome { WIN, TIE, NO_RECORD }

    /** WIN: 이긴 후보. TIE: 서로 다른 메뉴를 응원한 공동 1등. NO_RECORD: 유효 기록 없음. */
    public record Judgement(Outcome outcome, String candidateId, List<String> tiedPlayers) {}

    private DuelRules() {}

    /** 입력이 형식에 맞는지(개수·시각 범위·순서). 맞지 않으면 채점하지 않고 무기록이다. */
    public static boolean wellFormed(DuelGame game, List<Tap> taps) {
        if (taps == null || taps.size() > MAX_TAPS) return false;
        double prev = 0;
        for (Tap tap : taps) {
            if (Double.isNaN(tap.t()) || tap.t() < prev || tap.t() > game.limitMs()) return false;
            if (game == DuelGame.NUMBERS ? tap.n() < 1 || tap.n() > 9 : tap.n() != 0) return false;
            prev = tap.t();
        }
        return true;
    }

    /** 점수(작을수록 좋음). 무기록·실격이면 비어 있다. */
    public static OptionalLong score(DuelGame game, Params params, List<Tap> taps) {
        if (!wellFormed(game, taps)) return OptionalLong.empty();
        return switch (game) {
            case FIVE_SECONDS -> taps.isEmpty() ? OptionalLong.empty()
                    : OptionalLong.of(Math.abs(Math.round(taps.get(0).t()) - FIVE_TARGET_MS));
            case REACTION -> reaction(params.signalMs(), taps);
            case TIMING -> taps.isEmpty() ? OptionalLong.empty() : OptionalLong.of(timingError(taps.get(0).t()));
            case NUMBERS -> numbers(taps);
        };
    }

    private static OptionalLong reaction(int signalMs, List<Tap> taps) {
        for (Tap tap : taps) {
            long t = Math.round(tap.t());
            if (t < REACTION_IGNORE_MS) continue;          // 시작 직후 0.5초 터치는 무시
            if (t < signalMs) return OptionalLong.empty();   // 신호 전 터치: 실격
            if (t > signalMs + REACTION_WINDOW_MS) return OptionalLong.empty();
            return OptionalLong.of(t - signalMs);
        }
        return OptionalLong.empty();
    }

    /** 막대 위치(0=왼쪽 끝, 1=오른쪽 끝)의 중앙 오차를 0.01% 단위 정수로. 0 = 정중앙, 5000 = 끝. */
    static long timingError(double t) {
        double phase = t % (2.0 * TIMING_ONE_WAY_MS);
        double x = phase <= TIMING_ONE_WAY_MS ? phase : 2.0 * TIMING_ONE_WAY_MS - phase; // 0..1000
        return Math.round(Math.abs(x - TIMING_ONE_WAY_MS / 2.0) * 10_000.0 / TIMING_ONE_WAY_MS);
    }

    private static OptionalLong numbers(List<Tap> taps) {
        int next = 1, misses = 0;
        for (Tap tap : taps) {
            if (tap.n() == next) {
                if (++next == 10) return OptionalLong.of(Math.round(tap.t()) + (long) misses * MISS_PENALTY_MS);
            } else {
                misses++;
            }
        }
        return OptionalLong.empty();
    }

    /** 개인 기록 1등이 응원한 메뉴가 이긴다. 응원 인원·합산은 보지 않는다(D6). */
    public static Judgement judge(List<Entry> entries) {
        Long best = null;
        for (Entry e : entries) if (e.score() != null && (best == null || e.score() < best)) best = e.score();
        if (best == null) return new Judgement(Outcome.NO_RECORD, null, List.of());
        List<String> tied = new ArrayList<>();
        Set<String> menus = new LinkedHashSet<>();
        for (Entry e : entries) {
            if (best.equals(e.score())) {
                tied.add(e.playerId());
                menus.add(e.candidateId());
            }
        }
        if (menus.size() == 1) return new Judgement(Outcome.WIN, menus.iterator().next(), List.copyOf(tied));
        return new Judgement(Outcome.TIE, null, List.copyOf(tied));
    }
}
