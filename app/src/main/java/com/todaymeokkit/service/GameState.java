package com.todaymeokkit.service;

import java.util.List;
import java.util.Map;

/**
 * room_game.result JSON. 서버가 한 번 확정한 배정·추첨·경로·점수를 저장해
 * 새로고침·재시도에도 같은 결과를 준다 (명세 §6).
 * 어떤 값을 언제 보여 줄지는 RoomViewAssembler가 상태별로 정한다.
 *
 * @param origin   TIE(계열 동점 방식 투표 '랜덤'), RUNOFF(결선 재동점 룰렛).
 *                 이전 버전 기록: GAME(3차에서 게임 선택), MAJORITY_TIE(다수결 공동 1위)
 * @param supports 메뉴별 응원 인원 (응원 마감 후 확정)
 * @param via      실제로 승자를 정한 방식: ROULETTE, PINBALL, LADDER, FIVE_SECONDS
 *                 (5초 게임의 동점·무기록·무응원·방장 예외는 ROULETTE)
 * @param wheel    룰렛/핀볼 칸: 메뉴와 가중치(순서대로)
 */
public record GameState(
        String origin,
        Map<Long, Integer> supports,
        String via,
        List<Slice> wheel,
        Long winner,
        String revealAt,
        Ladder ladder,
        Five five) {

    public record Slice(Long menuId, int weight) {}

    /**
     * 사다리: 아래 도착 슬롯(메뉴), 가로선(level, col: col과 col+1 연결), 출발 번호(0부터)와 도착 위치.
     */
    public record Ladder(int levels, List<Long> bottoms, List<List<Integer>> rungs, Integer start, Integer end,
                         String startedBy) {}

    /** 5초 맞추기 결과. outcome: WIN, TIE_ROULETTE, NO_RECORD_ROULETTE, NO_SUPPORT_ROULETTE, HOST_FALLBACK */
    public record Five(String outcome, List<Team> teams) {}

    public record Team(Long menuId, Long avgErrorMs, int validCount, List<Player> players) {}

    public record Player(String nickname, Integer errorMs) {}

    public static final String ORIGIN_TIE = "TIE";
    public static final String ORIGIN_RUNOFF = "RUNOFF";

    public static GameState opened(String origin) {
        return new GameState(origin, null, null, null, null, null, null, null);
    }

    public GameState withSupports(Map<Long, Integer> s) { return new GameState(origin, s, via, wheel, winner, revealAt, ladder, five); }
    public GameState withLadder(Ladder l) { return new GameState(origin, supports, via, wheel, winner, revealAt, l, five); }
    public GameState withFive(Five f) { return new GameState(origin, supports, via, wheel, winner, revealAt, ladder, f); }
    public GameState decided(String via, List<Slice> wheel, Long winner, String revealAt) {
        return new GameState(origin, supports, via, wheel, winner, revealAt, ladder, five);
    }
}
