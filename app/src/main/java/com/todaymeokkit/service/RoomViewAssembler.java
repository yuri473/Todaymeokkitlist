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
    private final Payloads payloads;
    private final AppProperties props;

    public RoomViewAssembler(ParticipantRepository participants, RoomMenuRepository roomMenus,
                             RoomPhaseRepository phases, BallotRepository ballots, RoomGameRepository games,
                             RoomDecisionRepository decisions, Payloads payloads, AppProperties props) {
        this.participants = participants;
        this.roomMenus = roomMenus;
        this.phases = phases;
        this.ballots = ballots;
        this.games = games;
        this.decisions = decisions;
        this.payloads = payloads;
        this.props = props;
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

        List<RoomView.MenuItem> menuItems = roomMenus.findByRoomIdOrderByPosition(room.getId()).stream()
                .map(m -> new RoomView.MenuItem(m.getId().toString(), m.getName(), m.getNameEn(),
                        m.getCategory().name(), m.getOrigin().name()))
                .toList();

        Ballot mine = effective.get(me.getId());
        RoomView.Phase phase = open.map(ph -> new RoomView.Phase(ph.getId().toString(), ph.getKind().name(), ph.getAttempt()))
                .orElse(null);

        return new RoomView(room.getCode(), room.getTitle(), room.getState().name(), room.getStateVersion(),
                now.toString(), phase == null ? null : phase.id(), phase,
                room.getPhaseDueAt() == null ? null : room.getPhaseDueAt().toString(),
                active.size(), effective.size(), hostOnline, room.getCloseReason(),
                new RoomView.Self(me.getId().toString(), me.getNickname(), room.isHost(me), mine != null, canClaim),
                members, menuItems, candidateIds(room, open), mySuggestions(room, me, allSeats, activeIds),
                open.map(ph -> myBallot(ph, mine)).orElse(null), decision(room));
    }

    private List<String> candidateIds(BattleRoom room, Optional<RoomPhase> open) {
        List<Long> ids = switch (room.getState()) {
            case VETO, MAJORITY -> open.map(ph -> payloads.readIds(ph.getCandidates())).orElse(List.of());
            case CHOOSE -> phases.findFirstByRoomIdAndKindOrderByAttemptDesc(room.getId(), PhaseKind.VETO)
                    .filter(ph -> ph.getOutcome() != null)
                    .map(ph -> payloads.read(ph.getOutcome(), Payloads.Outcome.class).next())
                    .orElse(List.of());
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
            case MAJORITY -> new RoomView.MyBallot(null, null,
                    payloads.read(mine.getPayload(), Payloads.Majority.class).menuId().toString());
        };
    }

    private RoomView.Decision decision(BattleRoom room) {
        return decisions.findById(room.getId())
                .flatMap(d -> roomMenus.findById(d.getRoomMenuId())
                        .map(m -> new RoomView.Decision(m.getId().toString(), m.getName(), m.getNameEn(), d.getMethod())))
                .orElse(null);
    }
}
