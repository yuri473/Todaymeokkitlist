package com.todaymeokkit.service;

import com.todaymeokkit.api.ApiException;
import com.todaymeokkit.config.AppProperties;
import com.todaymeokkit.domain.*;
import com.todaymeokkit.repository.*;
import java.time.Clock;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 3차 게임 엔진 (명세 §6).
 * 응원(최대 20초) → 서버가 게임 종류를 균등 배정 → 진행 → GAME_REVEAL(연출) → CLOSED.
 * 승자·경로·난수는 서버가 한 번만 확정해 room_game.result에 저장한다.
 * 모든 변경은 방 행 잠금 아래에서 일어나 동시 클릭·타이머 경합에도 결과가 하나다.
 */
@Service
public class GameService {
    public static final int MAX_ELAPSED_MS = 10_000;
    public static final int TARGET_MS = 5_000;

    private final RoomAccess access;
    private final RoomViewAssembler views;
    private final ParticipantRepository participants;
    private final RoomGameRepository games;
    private final GamePlayerRepository players;
    private final RoomDecisionRepository decisions;
    private final GuestService guestService;
    private final Payloads payloads;
    private final GameRandom random;
    private final Clock clock;
    private final AppProperties props;

    public GameService(RoomAccess access, RoomViewAssembler views, ParticipantRepository participants,
                       RoomGameRepository games, GamePlayerRepository players, RoomDecisionRepository decisions,
                       GuestService guestService, Payloads payloads, GameRandom random, Clock clock,
                       AppProperties props) {
        this.access = access;
        this.views = views;
        this.participants = participants;
        this.games = games;
        this.players = players;
        this.decisions = decisions;
        this.guestService = guestService;
        this.payloads = payloads;
        this.random = random;
        this.clock = clock;
        this.props = props;
    }

    public record ActionResult(RoomView room, boolean created) {}

    // ================================================================ 시작

    /** 응원 단계를 연다. 호출자는 방을 잠근 상태여야 한다. origin: GAME 또는 MAJORITY_TIE. */
    public void openSupport(BattleRoom room, List<Long> candidates, String origin, Instant now) {
        Instant deadline = now.plusSeconds(props.game().supportSeconds());
        RoomGame game = new RoomGame(room.getId(), payloads.write(candidates), deadline);
        game.setResult(payloads.write(GameState.opened(origin)));
        games.save(game);
        room.setPhaseDueAt(deadline);
        room.changeState(RoomState.SUPPORT);
    }

    /**
     * 동점 후보만 같은 확률로 추첨한다 (명세 §9.3: 세부 메뉴 수에 비례하지 않는 균등 1회).
     * 방 잠금 내부에서 한 번 결과를 저장하므로 새로고침·재요청으로 다시 뽑지 않는다.
     * origin: GameState.ORIGIN_TIE 또는 ORIGIN_RUNOFF.
     */
    public void openUniformRoulette(BattleRoom room, List<Long> candidates, String origin, Instant now) {
        RoomGame game = new RoomGame(room.getId(), payloads.write(candidates), now);
        game.assign(GameType.ROULETTE);
        GameState state = GameState.opened(origin).withSupports(Map.of());
        uniformRoulette(room, game, state, candidates, now);
        games.save(game);
    }

    // ================================================================ 사용자 액션

    /** 응원: 최초 선택이 확정. 같은 메뉴 재시도는 200, 다른 메뉴는 409. */
    @Transactional
    public ActionResult support(Actor actor, String code, String menuIdText) {
        BattleRoom room = access.lock(code);
        Participant me = access.requireSeat(room, actor);
        RoomAccess.requireState(room, RoomState.SUPPORT);
        RoomGame game = game(room);
        Long menuId = parseId(menuIdText, "menuId");
        if (!payloads.readIds(game.getCandidates()).contains(menuId)) {
            throw RoomAccess.invalid("menuId", "게임 후보 중에서 골라 주세요.");
        }
        Instant now = now();
        GameSlots.Slot mine = slots(room).get(me.getId());
        if (mine != null) {
            if (mine.menuId().equals(menuId)) return new ActionResult(views.build(room, me, now), false);
            throw new ApiException(HttpStatus.CONFLICT, "SUPPORT_LOCKED", "이미 응원할 메뉴를 골랐어요.");
        }
        players.saveAndFlush(new GamePlayer(room.getId(), me.getId(), menuId, now));
        room.touchActivity(now);
        room.changeVersion();
        guestService.touch(actor.guestId());
        if (slots(room).size() >= activeCount(room)) closeSupport(room, game, now); // 전원 응원
        return new ActionResult(views.build(room, me, now), true);
    }

    /** 사다리: 방장이 출발 번호(1부터)를 고른다. */
    @Transactional
    public RoomView ladderPick(Actor actor, String code, int slot) {
        BattleRoom room = access.lock(code);
        Participant me = access.requireHost(room, actor);
        RoomAccess.requireState(room, RoomState.LADDER_PICK);
        RoomGame game = game(room);
        GameState state = state(game);
        if (slot < 1 || slot > state.ladder().bottoms().size()) {
            throw RoomAccess.invalid("slot", "1–" + state.ladder().bottoms().size() + " 중에서 골라 주세요.");
        }
        Instant now = now();
        finishLadder(room, game, state, slot - 1, "HOST", now);
        room.touchActivity(now);
        guestService.touch(actor.guestId());
        return views.build(room, me, now);
    }

    /** 5초: 응원자가 준비 표시. 전원 준비되면 바로 시작 예약. */
    @Transactional
    public RoomView ready(Actor actor, String code) {
        BattleRoom room = access.lock(code);
        Participant me = access.requireSeat(room, actor);
        RoomAccess.requireState(room, RoomState.SKILL_READY);
        RoomGame game = game(room);
        GameSlots.Slot mine = slots(room).get(me.getId());
        if (mine == null) throw new ApiException(HttpStatus.FORBIDDEN, "NOT_A_SUPPORTER", "응원한 사람만 참가할 수 있어요.");
        Instant now = now();
        if (!mine.ready()) {
            mine.support().ready(now);
            players.flush();
            room.touchActivity(now);
            room.changeVersion();
            guestService.touch(actor.guestId());
        }
        Map<Long, GameSlots.Slot> all = slots(room);
        if (all.values().stream().allMatch(GameSlots.Slot::ready)) startPlay(room, game, all, now);
        return views.build(room, me, now);
    }

    /** 5초: 방장이 준비한 사람만으로 시작. */
    @Transactional
    public RoomView startReady(Actor actor, String code) {
        BattleRoom room = access.lock(code);
        Participant me = access.requireHost(room, actor);
        RoomAccess.requireState(room, RoomState.SKILL_READY);
        Map<Long, GameSlots.Slot> all = slots(room);
        if (all.values().stream().noneMatch(GameSlots.Slot::ready)) {
            throw new ApiException(HttpStatus.CONFLICT, "NO_READY_PLAYERS", "준비한 사람이 없어요.");
        }
        Instant now = now();
        startPlay(room, game(room), all, now);
        room.touchActivity(now);
        guestService.touch(actor.guestId());
        return views.build(room, me, now);
    }

    /** 5초: 준비자가 0명일 때 방장이 '룰렛으로 정하기' → 게임 후보 전체 균등 룰렛. */
    @Transactional
    public RoomView fallback(Actor actor, String code) {
        BattleRoom room = access.lock(code);
        Participant me = access.requireHost(room, actor);
        RoomAccess.requireState(room, RoomState.SKILL_READY);
        if (slots(room).values().stream().anyMatch(GameSlots.Slot::ready)) {
            throw new ApiException(HttpStatus.CONFLICT, "PLAYERS_READY", "준비한 사람이 있으면 게임으로 진행해 주세요.");
        }
        RoomGame game = game(room);
        Instant now = now();
        GameState state = state(game).withFive(new GameState.Five("HOST_FALLBACK", List.of()));
        uniformRoulette(room, game, state, payloads.readIds(game.getCandidates()), now);
        room.touchActivity(now);
        guestService.touch(actor.guestId());
        return views.build(room, me, now);
    }

    /**
     * 5초: 각 기기에서 잰 경과 밀리초를 한 번 제출.
     * 예정 시각 전·최종 기한 후 제출, 플레이 슬롯이 없는 사람, 중복 제출은 거절한다.
     * 브라우저 값은 수정 가능한 입력이라 경쟁용 부정 방지 수준은 보장하지 않는다 (명세 §6).
     */
    @Transactional
    public ActionResult record(Actor actor, String code, Integer elapsedMs) {
        BattleRoom room = access.lock(code);
        Participant me = access.requireSeat(room, actor);
        RoomAccess.requireState(room, RoomState.SKILL_PLAY);
        RoomGame game = game(room);
        if (elapsedMs == null || elapsedMs < 0 || elapsedMs > MAX_ELAPSED_MS) {
            throw RoomAccess.invalid("elapsedMs", "기록은 0–10000ms 사이여야 해요.");
        }
        Instant now = now();
        if (now.isBefore(game.getStartAt()) || now.isAfter(game.getPlayDeadline())) {
            throw new ApiException(HttpStatus.CONFLICT, "OUTSIDE_PLAY_WINDOW", "기록을 받을 수 있는 시간이 아니에요.");
        }
        GameSlots.Slot mine = slots(room).get(me.getId());
        if (mine == null || !mine.counted()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "NOT_A_PLAYER", "이번 경기 참가자가 아니에요.");
        }
        if (mine.hasRecord()) {
            throw new ApiException(HttpStatus.CONFLICT, "RECORD_EXISTS", "이미 기록을 냈어요.");
        }
        mine.support().record(elapsedMs, now);
        players.flush();
        room.touchActivity(now);
        room.changeVersion();
        guestService.touch(actor.guestId());
        Map<Long, GameSlots.Slot> all = slots(room);
        if (all.values().stream().filter(GameSlots.Slot::counted).allMatch(GameSlots.Slot::hasRecord)) {
            tallyFive(room, game, all, now); // 전원 기록 수신 즉시 집계
        }
        return new ActionResult(views.build(room, me, now), true);
    }

    // ================================================================ 타이머

    /** 기한이 된 게임 단계를 진행한다. 호출자는 방을 잠근 상태여야 한다. */
    public void onDue(BattleRoom room, Instant now) {
        if (room.getPhaseDueAt() == null || room.getPhaseDueAt().isAfter(now)) return;
        RoomGame game = games.findById(room.getId()).orElse(null);
        if (game == null) return;
        switch (room.getState()) {
            case SUPPORT -> closeSupport(room, game, now);
            case LADDER_PICK -> {
                GameState state = state(game);
                finishLadder(room, game, state, random.nextInt(state.ladder().bottoms().size()), "TIMEOUT", now);
            }
            case SKILL_PLAY -> tallyFive(room, game, slots(room), now);
            case GAME_REVEAL -> finish(room, game, now);
            default -> room.setPhaseDueAt(null);
        }
    }

    // ================================================================ 진행 로직

    /** 응원 마감: 응원 수 확정 → 게임 종류 균등 배정 → 바로 공개·진행. */
    private void closeSupport(BattleRoom room, RoomGame game, Instant now) {
        List<Long> candidates = payloads.readIds(game.getCandidates());
        Map<Long, Integer> supports = new LinkedHashMap<>();
        candidates.forEach(id -> supports.put(id, 0));
        for (GameSlots.Slot s : slots(room).values()) supports.merge(s.menuId(), 1, Integer::sum);

        GameType type = GameType.values()[random.nextInt(GameType.values().length)];
        game.assign(type);
        GameState state = state(game).withSupports(supports);

        switch (type) {
            case ROULETTE, PINBALL -> {
                List<GameState.Slice> wheel = weightedWheel(candidates, supports);
                reveal(room, game, state, type.name(), wheel, pick(wheel), now);
            }
            case LADDER -> {
                GameState.Ladder ladder = buildLadder(candidates, supports);
                game.setResult(payloads.write(state.withLadder(ladder)));
                Instant due = now.plusSeconds(props.game().ladderPickSeconds());
                room.setPhaseDueAt(due);
                room.changeState(RoomState.LADDER_PICK);
            }
            case FIVE_SECONDS -> {
                int supporters = supports.values().stream().mapToInt(Integer::intValue).sum();
                if (supporters == 0) {
                    // 응원자가 없으면 즉시 전체 후보 균등 룰렛
                    uniformRoulette(room, game, state.withFive(new GameState.Five("NO_SUPPORT_ROULETTE", List.of())),
                            candidates, now);
                } else {
                    game.setResult(payloads.write(state));
                    room.setPhaseDueAt(null); // 전원 준비 또는 방장 결정을 기다린다
                    room.changeState(RoomState.SKILL_READY);
                }
            }
        }
    }

    /** 운 게임 가중치: 응원이 하나라도 있으면 응원 수 비례(0명 후보는 0), 없으면 균등. */
    static List<GameState.Slice> weightedWheel(List<Long> candidates, Map<Long, Integer> supports) {
        int total = candidates.stream().mapToInt(id -> supports.getOrDefault(id, 0)).sum();
        List<GameState.Slice> wheel = new ArrayList<>();
        for (Long id : candidates) {
            int w = total == 0 ? 1 : supports.getOrDefault(id, 0);
            if (w > 0) wheel.add(new GameState.Slice(id, w));
        }
        return wheel;
    }

    private Long pick(List<GameState.Slice> wheel) {
        int total = wheel.stream().mapToInt(GameState.Slice::weight).sum();
        int r = random.nextInt(total);
        for (GameState.Slice s : wheel) {
            if (r < s.weight()) return s.menuId();
            r -= s.weight();
        }
        throw new IllegalStateException();
    }

    private void uniformRoulette(BattleRoom room, RoomGame game, GameState state, List<Long> menuIds, Instant now) {
        List<GameState.Slice> wheel = menuIds.stream().map(id -> new GameState.Slice(id, 1)).toList();
        reveal(room, game, state, "ROULETTE", wheel, pick(wheel), now);
    }

    /** 승자 확정 → GAME_REVEAL. 연출 후 CLOSED. 경로·승자는 이때부터 공개. */
    private void reveal(BattleRoom room, RoomGame game, GameState state, String via, List<GameState.Slice> wheel,
                        Long winner, Instant now) {
        Instant revealAt = now.plusMillis(props.game().animationMs());
        game.setResult(payloads.write(state.decided(via, wheel, winner, revealAt.toString())));
        room.setPhaseDueAt(revealAt);
        room.changeState(RoomState.GAME_REVEAL);
    }

    private void finish(BattleRoom room, RoomGame game, Instant now) {
        GameState state = state(game);
        DecisionMethod method = switch (state.origin()) {
            case GameState.ORIGIN_TIE -> DecisionMethod.TIE_RANDOM;
            case GameState.ORIGIN_RUNOFF -> DecisionMethod.RUNOFF_RANDOM;
            case "MAJORITY_TIE" -> DecisionMethod.MAJORITY_TIE_GAME;
            default -> DecisionMethod.GAME;
        };
        decisions.save(new RoomDecision(room.getId(), state.winner(), method.name(), now));
        room.close(CloseReason.DECIDED, now);
    }

    // ---------------------------------------------------------------- 사다리

    /**
     * 응원 수만큼 도착 슬롯(0응원이면 후보당 1개)을 만들고 균등 셔플한다.
     * 출발 번호는 슬롯 수와 같고, 가로선은 인접 슬롯 교환이라 출발-도착이 일대일이다.
     */
    private GameState.Ladder buildLadder(List<Long> candidates, Map<Long, Integer> supports) {
        int total = supports.values().stream().mapToInt(Integer::intValue).sum();
        List<Long> bottoms = new ArrayList<>();
        for (Long id : candidates) {
            int copies = total == 0 ? 1 : supports.getOrDefault(id, 0);
            for (int i = 0; i < copies; i++) bottoms.add(id);
        }
        for (int i = bottoms.size() - 1; i > 0; i--) Collections.swap(bottoms, i, random.nextInt(i + 1)); // Fisher–Yates
        int n = bottoms.size();
        int levels = Math.max(6, Math.min(16, n * 2));
        List<List<Integer>> rungs = new ArrayList<>();
        for (int level = 0; level < levels; level++) {
            int col = 0;
            while (col < n - 1) {
                if (random.nextInt(2) == 0) {
                    rungs.add(List.of(level, col));
                    col += 2; // 같은 높이에서 붙어 있는 가로선 금지
                } else col++;
            }
        }
        return new GameState.Ladder(levels, bottoms, rungs, null, null, null);
    }

    static int ladderEnd(GameState.Ladder ladder, int start) {
        Set<String> rung = ladder.rungs().stream().map(r -> r.get(0) + ":" + r.get(1)).collect(Collectors.toSet());
        int pos = start;
        for (int level = 0; level < ladder.levels(); level++) {
            if (rung.contains(level + ":" + pos)) pos++;
            else if (rung.contains(level + ":" + (pos - 1))) pos--;
        }
        return pos;
    }

    private void finishLadder(BattleRoom room, RoomGame game, GameState state, int start, String startedBy, Instant now) {
        GameState.Ladder l = state.ladder();
        int end = ladderEnd(l, start);
        GameState.Ladder done = new GameState.Ladder(l.levels(), l.bottoms(), l.rungs(), start, end, startedBy);
        reveal(room, game, state.withLadder(done), "LADDER", null, l.bottoms().get(end), now);
    }

    // ---------------------------------------------------------------- 5초 맞추기

    private void startPlay(BattleRoom room, RoomGame game, Map<Long, GameSlots.Slot> all, Instant now) {
        for (GameSlots.Slot s : all.values()) if (s.ready()) s.support().fixSlot();
        Instant startAt = now.plusSeconds(props.game().fiveSecondsLeadSeconds());
        Instant deadline = startAt.plusMillis(MAX_ELAPSED_MS).plusSeconds(props.game().recordGraceSeconds());
        game.schedule(startAt, deadline);
        players.flush();
        room.setPhaseDueAt(deadline);
        room.changeState(RoomState.SKILL_PLAY);
    }

    /**
     * 오차 = |elapsed − 5000|. 기록 없는 사람은 분모에서 제외.
     * 팀 평균 비교는 합계 × 상대 유효 인원의 정수 비교(표시만 반올림).
     * 한 팀만 유효하면 그 팀, 동점은 공동 1위만 균등 룰렛, 기록 0개면 게임 후보 전체 균등 룰렛.
     */
    private void tallyFive(BattleRoom room, RoomGame game, Map<Long, GameSlots.Slot> all, Instant now) {
        Map<Long, String> names = new HashMap<>();
        participants.findByRoomIdOrderById(room.getId()).forEach(p -> names.put(p.getId(), p.getNickname()));
        Map<Long, long[]> sums = new LinkedHashMap<>(); // menuId → {합계, 유효 인원}
        Map<Long, List<GameState.Player>> roster = new LinkedHashMap<>();
        for (GameSlots.Slot s : all.values()) {
            if (!s.counted()) continue;
            Integer error = s.hasRecord() ? Math.abs(s.record().getElapsedMs() - TARGET_MS) : null;
            roster.computeIfAbsent(s.menuId(), k -> new ArrayList<>()).add(new GameState.Player(names.get(s.rep()), error));
            long[] acc = sums.computeIfAbsent(s.menuId(), k -> new long[2]);
            if (error != null) { acc[0] += error; acc[1]++; }
        }
        List<GameState.Team> teams = new ArrayList<>();
        roster.forEach((menuId, list) -> {
            long[] acc = sums.get(menuId);
            Long avg = acc[1] == 0 ? null : Math.round((double) acc[0] / acc[1]);
            teams.add(new GameState.Team(menuId, avg, (int) acc[1], list));
        });

        List<Long> valid = sums.entrySet().stream().filter(e -> e.getValue()[1] > 0).map(Map.Entry::getKey).toList();
        GameState state = state(game);
        if (valid.isEmpty()) {
            uniformRoulette(room, game, state.withFive(new GameState.Five("NO_RECORD_ROULETTE", teams)),
                    payloads.readIds(game.getCandidates()), now);
            return;
        }
        List<Long> best = new ArrayList<>();
        for (Long id : valid) {
            if (best.isEmpty()) { best.add(id); continue; }
            long[] a = sums.get(id), b = sums.get(best.get(0));
            long cmp = a[0] * b[1] - b[0] * a[1]; // a평균 − b평균 의 부호 (정수 비교)
            if (cmp < 0) { best.clear(); best.add(id); }
            else if (cmp == 0) best.add(id);
        }
        if (best.size() == 1) {
            reveal(room, game, state.withFive(new GameState.Five("WIN", teams)), "FIVE_SECONDS", null, best.get(0), now);
        } else {
            uniformRoulette(room, game, state.withFive(new GameState.Five("TIE_ROULETTE", teams)), best, now);
        }
    }

    // ---------------------------------------------------------------- 도우미

    private Map<Long, GameSlots.Slot> slots(BattleRoom room) {
        List<Participant> seats = participants.findByRoomIdOrderById(room.getId());
        Set<Long> active = seats.stream().filter(Participant::isActive).map(Participant::getId).collect(Collectors.toSet());
        return GameSlots.compute(players.findByRoomIdOrderBySelectedAtAscParticipantIdAsc(room.getId()), seats, active);
    }

    private int activeCount(BattleRoom room) {
        return participants.findActiveByRoomId(room.getId()).size();
    }

    private RoomGame game(BattleRoom room) {
        return games.findById(room.getId())
                .orElseThrow(() -> new ApiException(HttpStatus.CONFLICT, "STATE_CHANGED", "방 상태가 바뀌었어요."));
    }

    private GameState state(RoomGame game) {
        return payloads.read(game.getResult(), GameState.class);
    }

    private static Long parseId(String text, String field) {
        try {
            return Long.valueOf(text);
        } catch (RuntimeException e) {
            throw RoomAccess.invalid(field, "잘못된 ID예요.");
        }
    }

    private Instant now() {
        return Instant.now(clock);
    }
}
