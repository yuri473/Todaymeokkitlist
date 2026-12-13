package com.todaymeokkit.service;

import com.todaymeokkit.config.AppProperties;
import com.todaymeokkit.domain.*;
import com.todaymeokkit.repository.*;
import java.time.Instant;
import java.util.*;
import org.springframework.stereotype.Component;

/** RoomView 조립. 호출자의 트랜잭션 안에서 실행한다. */
@Component
public class RoomViewAssembler {
    private final ParticipantRepository participants;
    private final RoomMenuRepository roomMenus;
    private final RoomPhaseRepository phases;
    private final BallotRepository ballots;
    private final RoomGameRepository games;
    private final RoomDecisionRepository decisions;
    private final GamePlayerRepository gamePlayers;
    private final Payloads payloads;
    private final AppProperties props;
    private final RecommendationService recommendations;
    private final FoodFeatures foodFeatures;

    public RoomViewAssembler(ParticipantRepository participants, RoomMenuRepository roomMenus,
                             RoomPhaseRepository phases, BallotRepository ballots, RoomGameRepository games,
                             RoomDecisionRepository decisions, GamePlayerRepository gamePlayers, Payloads payloads,
                             AppProperties props, RecommendationService recommendations, FoodFeatures foodFeatures) {
        this.gamePlayers = gamePlayers;
        this.participants = participants;
        this.roomMenus = roomMenus;
        this.phases = phases;
        this.ballots = ballots;
        this.games = games;
        this.decisions = decisions;
        this.payloads = payloads;
        this.props = props;
        this.recommendations = recommendations;
        this.foodFeatures = foodFeatures;
    }

    public RoomView build(BattleRoom room, Participant me, Instant now) {
        List<Participant> allSeats = participants.findByRoomIdOrderById(room.getId());
        List<Participant> active = participants.findActiveByRoomId(room.getId());
        Set<Long> activeIds = new HashSet<>();
        active.forEach(p -> activeIds.add(p.getId()));
        int window = props.host().onlineWindowSeconds();

        Optional<RoomPhase> open = phases.findFirstByRoomIdAndClosedAtIsNullOrderByIdDesc(room.getId());
        Map<Long, Ballot> effective = open
                .map(ph -> Tally.effective(ballots.findByPhaseIdOrderBySubmittedAtAscIdAsc(ph.getId()), allSeats, activeIds))
                .orElse(Map.of());

        List<RoomView.Member> members = new ArrayList<>();
        for (int i = 0; i < active.size(); i++) {
            Participant p = active.get(i);
            members.add(new RoomView.Member(p.getId().toString(), p.getNickname(), i + 1, room.isHost(p),
                    p.isOnline(now, window), effective.containsKey(p.getId())));
        }
        boolean hostOnline = active.stream().filter(room::isHost).anyMatch(p -> p.isOnline(now, window));
        boolean canClaim = !room.isHost(me) && room.getState() != RoomState.CLOSED
                && HostRules.eligibleClaimer(room, active, now, props).map(p -> p.getId().equals(me.getId())).orElse(false);

        List<RoomView.MenuItem> menuItems = menuItems(roomMenus.findByRoomIdOrderByPosition(room.getId()));

        Ballot mine = effective.get(me.getId());
        RoomView.Phase phase = open.map(ph -> new RoomView.Phase(ph.getId().toString(), ph.getKind().name(), ph.getAttempt()))
                .orElse(null);

        return new RoomView(room.getCode(), room.getTitle(), room.getState().name(), room.getStateVersion(),
                now.toString(), phase == null ? null : phase.id(), phase,
                room.getPhaseDueAt() == null ? null : room.getPhaseDueAt().toString(),
                active.size(), effective.size(), hostOnline, room.getCloseReason(),
                new RoomView.Self(me.getId().toString(), me.getNickname(), room.isHost(me), mine != null, canClaim),
                members, menuItems, candidateIds(room, open), mySuggestions(room, me, allSeats, activeIds),
                open.map(ph -> myBallot(ph, mine)).orElse(null), decision(room),
                game(room, me, allSeats, activeIds, now),
                room.getGroupId() == null ? null : room.getGroupId().toString(),
                room.getState() == RoomState.CHOOSE && phases.findFirstByRoomIdAndKindOrderByAttemptDesc(room.getId(), PhaseKind.MAJORITY)
                        .filter(ph -> ph.getOutcome() != null).isPresent(),
                room.getState() == RoomState.REASONS ? recommendations.questions(room, me) : List.of(),
                room.getState() == RoomState.SUGGEST ? pastExcluded(room, me) : List.of(),
                tiedFamilies(room), recommendation(room));
    }

    /**
     * 후보 목록. 기본 그리드 행은 대분류·칸·계열·펼치기 순서를 함께 준다.
     * 그리드 열이 없는 기존 대표 메뉴(source=none, 이 기능 이전에 만든 방)는 5분류를 같은 이름의 대분류로 옮기고
     * 목록 순서대로 칸 번호를 붙여서 화면이 한 가지 방식으로 그리게 한다.
     */
    private List<RoomView.MenuItem> menuItems(List<RoomMenu> rows) {
        Map<String, Integer> legacySlots = new HashMap<>();
        List<RoomView.MenuItem> items = new ArrayList<>();
        for (RoomMenu m : rows) {
            String category = m.getDisplayCategory();
            Integer slot = m.getGridSlot() == null ? null : (int) m.getGridSlot();
            if (category == null && m.getOrigin() == MenuOrigin.DEFAULT) {
                category = m.getCategory().name();
                slot = legacySlots.merge(category, 1, Integer::sum);
            }
            items.add(new RoomView.MenuItem(m.getId().toString(), m.getName(),
                    foodFeatures.englishName(m.getNameKey(), m.getNameEn()), m.getCategory().name(), m.getOrigin().name(),
                    category, slot, m.getFamilyKey(), m.getExpandOrder() == null ? null : (int) m.getExpandOrder()));
        }
        return items;
    }

    /** 본인 최근 종료 방 하나의 실제 절대 제외 메뉴만 현재 후보와 대조한다. */
    private List<String> pastExcluded(BattleRoom room, Participant me) {
        if (me.getUserId() == null) return List.of();
        List<Participant> previous = participants.findPreviousClosedSeats(me.getUserId(), room.getId(),
                RoomState.CLOSED, org.springframework.data.domain.PageRequest.of(0, 1));
        if (previous.isEmpty()) return List.of();
        Participant seat = previous.get(0);
        var phase = phases.findFirstByRoomIdAndKindOrderByAttemptDesc(seat.getRoomId(), PhaseKind.VETO);
        if (phase.isEmpty() || phase.get().getOutcome() == null) return List.of();
        List<Participant> all = participants.findByRoomIdOrderById(seat.getRoomId());
        Ballot ballot = Tally.effective(ballots.findByPhaseIdOrderBySubmittedAtAscIdAsc(phase.get().getId()),
                all, Set.of(seat.getId())).get(seat.getId());
        if (ballot == null) return List.of();
        Set<String> excluded = new HashSet<>();
        for (var entry : payloads.read(ballot.getPayload(), Payloads.Veto.class).vetoes()) {
            if ("CANNOT_EAT".equals(entry.reason()))
                roomMenus.findById(entry.menuId()).ifPresent(menu -> excluded.add(menu.getNameKey()));
        }
        List<String> result = new ArrayList<>();
        for (RoomMenu menu : roomMenus.findByRoomIdOrderByPosition(room.getId())) {
            if (excluded.contains(menu.getNameKey())) result.add(menu.getId().toString());
        }
        return result;
    }

    private static final Set<RoomState> GAME_STATES = EnumSet.of(RoomState.SUPPORT, RoomState.LADDER_PICK,
            RoomState.SKILL_READY, RoomState.SKILL_PLAY, RoomState.GAME_REVEAL);

    private RoomView.Game game(BattleRoom room, Participant me, List<Participant> allSeats, Set<Long> activeIds,
                               Instant now) {
        boolean closedWithGame = room.getState() == RoomState.CLOSED && games.existsById(room.getId());
        if (!GAME_STATES.contains(room.getState()) && !closedWithGame) return null;
        RoomGame g = games.findById(room.getId()).orElse(null);
        if (g == null) return null;
        GameState st = payloads.read(g.getResult(), GameState.class);
        Map<Long, GameSlots.Slot> slots = GameSlots.compute(
                gamePlayers.findByRoomIdOrderBySelectedAtAscParticipantIdAsc(room.getId()), allSeats, activeIds);
        GameSlots.Slot mine = slots.get(me.getId());
        boolean supportOpen = room.getState() == RoomState.SUPPORT;

        Map<String, Integer> supports = null;
        if (!supportOpen && st.supports() != null) {
            supports = new LinkedHashMap<>();
            for (var e : st.supports().entrySet()) supports.put(e.getKey().toString(), e.getValue());
        }

        RoomView.LadderView ladder = null;
        if (st.ladder() != null) {
            GameState.Ladder l = st.ladder();
            boolean picked = l.start() != null;
            ladder = new RoomView.LadderView(l.bottoms().size(), picked ? l.levels() : null,
                    picked ? l.bottoms().stream().map(String::valueOf).toList() : null,
                    picked ? l.rungs() : null, l.start(), l.end());
        }

        RoomView.Reveal reveal = null;
        if (st.winner() != null) {
            RoomView.FiveView five = st.five() == null ? null : new RoomView.FiveView(st.five().outcome(),
                    st.five().teams().stream().map(t -> new RoomView.Team(t.menuId().toString(), t.avgErrorMs(),
                            t.validCount(), t.players().stream()
                            .map(p -> new RoomView.Player(p.nickname(), p.errorMs())).toList())).toList());
            reveal = new RoomView.Reveal(st.via(), st.winner().toString(), st.revealAt(),
                    st.wheel() == null ? null : st.wheel().stream()
                            .map(x -> new RoomView.Slice(x.menuId().toString(), x.weight())).toList(), five);
        }

        long counted = slots.values().stream().filter(GameSlots.Slot::counted).count();
        long recorded = slots.values().stream().filter(s -> s.counted() && s.hasRecord()).count();
        return new RoomView.Game(
                supportOpen ? null : g.getGameType(),
                g.getSupportDeadline().toString(),
                slots.size(),
                mine == null ? null : mine.menuId().toString(),
                supports, ladder,
                (int) slots.values().stream().filter(GameSlots.Slot::ready).count(),
                mine != null && mine.ready(),
                room.getState() == RoomState.SKILL_PLAY && mine != null && mine.counted() && !mine.hasRecord(),
                mine != null && mine.hasRecord(),
                (int) counted, (int) recorded,
                g.getStartAt() == null ? null : g.getStartAt().toString(),
                g.getPlayDeadline() == null ? null : g.getPlayDeadline().toString(),
                reveal);
    }

    private List<String> candidateIds(BattleRoom room, Optional<RoomPhase> open) {
        List<Long> ids = switch (room.getState()) {
            case VETO, CHOOSE, MAJORITY, FAILED, REASONS, RECOMMEND ->
                    open.map(ph -> payloads.readIds(ph.getCandidates())).orElse(List.of());
            case SUPPORT, LADDER_PICK, SKILL_READY, SKILL_PLAY, GAME_REVEAL -> games.findById(room.getId())
                    .map(g -> payloads.readIds(g.getCandidates())).orElse(List.of());
            default -> List.of();
        };
        return ids.stream().map(String::valueOf).toList();
    }

    private List<String> mySuggestions(BattleRoom room, Participant me, List<Participant> allSeats, Set<Long> activeIds) {
        return phases.findFirstByRoomIdAndKindOrderByAttemptDesc(room.getId(), PhaseKind.SUGGEST)
                .map(ph -> Tally.effective(ballots.findByPhaseIdOrderBySubmittedAtAscIdAsc(ph.getId()), allSeats, activeIds)
                        .get(me.getId()))
                .map(b -> payloads.read(b.getPayload(), Payloads.Suggest.class).menuIds().stream()
                        .map(String::valueOf).toList())
                .orElse(List.of());
    }

    private RoomView.MyBallot myBallot(RoomPhase phase, Ballot mine) {
        if (mine == null) return null;
        return switch (phase.getKind()) {
            case SUGGEST -> new RoomView.MyBallot(payloads.read(mine.getPayload(), Payloads.Suggest.class)
                    .menuIds().stream().map(String::valueOf).toList(), null, null);
            case VETO -> new RoomView.MyBallot(null, payloads.read(mine.getPayload(), Payloads.Veto.class)
                    .vetoes().stream().map(v -> new RoomView.VetoItem(v.menuId().toString(), v.reason())).toList(), null);
            case REASONS -> new RoomView.MyBallot(null, null, null, null,
                    payloads.read(mine.getPayload(), Payloads.ReasonAnswers.class).answers().stream()
                            .map(a -> new RoomView.ReasonAnswer(a.menuId().toString(), a.reasons(), a.strict())).toList());
            case RECOMMEND -> new RoomView.MyBallot(payloads.read(mine.getPayload(), Payloads.Suggest.class).menuIds().stream().map(String::valueOf).toList(), null, null);
            case MAJORITY -> new RoomView.MyBallot(null, null,
                    payloads.read(mine.getPayload(), Payloads.Majority.class).menuId().toString());
            case METHOD, RETRY -> new RoomView.MyBallot(null, null, null,
                    payloads.read(mine.getPayload(), Payloads.Method.class).method());
        };
    }

    /** 재추천 그룹 (계산 시점 저장값). REASONS 단계가 닫힌 뒤에만 있다. */
    private RoomView.Recommendation recommendation(BattleRoom room) {
        return phases.findFirstByRoomIdAndKindOrderByAttemptDesc(room.getId(), PhaseKind.REASONS)
                .filter(ph -> ph.getOutcome() != null)
                .map(ph -> RecommendationService.view(payloads.read(ph.getOutcome(), Payloads.Outcome.class).recommendation()))
                .orElse(null);
    }

    private RoomView.Decision decision(BattleRoom room) {
        Optional<Payloads.Outcome> veto = vetoOutcome(room);
        return decisions.findById(room.getId())
                .flatMap(d -> roomMenus.findById(d.getRoomMenuId()).map(m -> {
                    Optional<Payloads.FamilyOutcome> family = veto.flatMap(o -> o.familyOf(m.getId()));
                    return family.map(f -> new RoomView.Decision(m.getId().toString(), f.name(), f.nameEn(),
                                    d.getMethod(), f.menuIds().stream().map(String::valueOf).toList()))
                            .orElse(new RoomView.Decision(m.getId().toString(), m.getName(),
                                    foodFeatures.englishName(m.getNameKey(), m.getNameEn()), d.getMethod(),
                                    List.of(m.getId().toString())));
                }))
                .orElse(null);
    }

    private Optional<Payloads.Outcome> vetoOutcome(BattleRoom room) {
        return phases.findFirstByRoomIdAndKindOrderByAttemptDesc(room.getId(), PhaseKind.VETO)
                .filter(ph -> ph.getOutcome() != null && !ph.getOutcome().contains("\"aborted\""))
                .map(ph -> payloads.read(ph.getOutcome(), Payloads.Outcome.class));
    }

    /** 최초 판정의 공동 최고 계열. 단독 결정·실패·이전 버전 기록이면 빈 목록. */
    private List<RoomView.TiedFamily> tiedFamilies(BattleRoom room) {
        Payloads.Outcome o = vetoOutcome(room).orElse(null);
        if (o == null || o.top() == null || o.top().size() < 2 || o.families() == null) return List.of();
        return o.families().stream().filter(f -> o.top().contains(f.key()))
                .map(f -> new RoomView.TiedFamily(f.representative().toString(), f.name(), f.nameEn(),
                        f.menuIds().stream().map(String::valueOf).toList(), f.support(), f.dislike(), f.net()))
                .toList();
    }
}
