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
 * 1차 제안 · 2차 일반 불호/절대 제외 · 최초 계열 판정 · 동점 시 방식 투표와 결선 (명세 §9).
 * 마감 전 표 수정 가능, 전원 확정 시 자동 진행, 방장은 한 표 이상이면 조기 마감.
 * 방식 투표와 결선은 60초, 실패 후 재추천 투표는 30초 기한이 있어 표가 없어도 마감된다(N 고정, 실제 유효 표만 집계).
 * 같은 방의 모든 변경은 방 행 잠금으로 직렬화되어 마지막 표가 동시에 들어와도 전이는 한 번만 일어난다.
 */
@Service
public class VotingService {
    public static final int MAX_SUGGESTIONS = 3;
    private static final int CATALOG_PAGE = 20;
    /** 카탈로그 검색 결과 상한 (방 후보와 합쳐 CATALOG_PAGE씩 나눠 보여 준다). */
    private static final int CATALOG_SEARCH_LIMIT = 50;
    /** 방식 투표·결선 기한 (명세 §9.3). */
    /** 계열 동점의 방식 투표·결선 기한 (명세 §9.3의 30초를 최종 UI 검수에서 60초로 변경 승인, UI-22). */
    public static final int TIE_VOTE_SECONDS = 60;
    /** 최초 실패 뒤 재추천 여부 투표 기한 (명세 §9.4 그대로). */
    public static final int RETRY_VOTE_SECONDS = 30;
    /** 결정 방식. 유효 득표 동률이면 이 순서가 앞선다: 다시 투표 > 랜덤 > 종료 (명세 §9.3). */
    public static final List<String> METHODS = List.of("REVOTE", "RANDOM", "END");
    /** 최초 실패 후 재추천 여부 (명세 §9.4). */
    public static final List<String> RETRY_CHOICES = List.of("RETRY", "END");

    private final RoomAccess access;
    private final RoomViewAssembler views;
    private final ParticipantRepository participants;
    private final RoomPhaseRepository phases;
    private final BallotRepository ballots;
    private final RoomMenuRepository roomMenus;
    private final MenuCatalog menuCatalog;
    private final RoomGameRepository games;
    private final RoomDecisionRepository decisions;
    private final GuestService guestService;
    private final GameService gameService;
    private final Payloads payloads;
    private final Clock clock;
    private final AppProperties props;
    private final RecommendationService recommendations;
    private final FamilyNames familyNames;
    private final RoomResults results;

    public VotingService(RoomAccess access, RoomViewAssembler views, ParticipantRepository participants,
                         RoomPhaseRepository phases, BallotRepository ballots, RoomMenuRepository roomMenus,
                         MenuCatalog menuCatalog, RoomGameRepository games, RoomDecisionRepository decisions,
                         GuestService guestService, GameService gameService, Payloads payloads, Clock clock,
                         AppProperties props, RecommendationService recommendations, FamilyNames familyNames,
                         RoomResults results) {
        this.results = results;
        this.familyNames = familyNames;
        this.gameService = gameService;
        this.access = access;
        this.views = views;
        this.participants = participants;
        this.phases = phases;
        this.ballots = ballots;
        this.roomMenus = roomMenus;
        this.menuCatalog = menuCatalog;
        this.games = games;
        this.decisions = decisions;
        this.guestService = guestService;
        this.payloads = payloads;
        this.clock = clock;
        this.props = props;
        this.recommendations = recommendations;
    }

    public record SubmitResult(RoomView room, boolean created) {}

    // ================================================================ 표 확정

    /**
     * 현재 단계에 표를 확정한다.
     * 같은 내용 재시도는 기존 표로 200, 다른 내용은 마감 전 수정.
     * phaseId가 현재 열린 단계가 아니면(늦은 요청) 409 PHASE_CLOSED.
     */
    @Transactional
    public SubmitResult submit(Actor actor, String code, String phaseIdText, BallotInput input) {
        BattleRoom room = access.lock(code);
        Participant me = access.requireSeat(room, actor);
        RoomPhase phase = requireOpenPhase(room, phaseIdText);
        Instant now = now();

        String payload = switch (phase.getKind()) {
            case SUGGEST -> payloads.write(normalizeSuggest(room, input));
            case VETO -> payloads.write(normalizeVeto(room, me, phase, input));
            case MAJORITY -> payloads.write(normalizeMajority(phase, input));
            case METHOD -> payloads.write(normalizeMethod(input, METHODS));
            case RETRY -> payloads.write(normalizeMethod(input, RETRY_CHOICES));
            case REASONS -> payloads.write(recommendations.validate(room, me, input));
            case RECOMMEND -> payloads.write(normalizeRecommendation(phase, input));
        };

        Optional<Ballot> existing = myEffectiveBallot(room, phase, me);
        if (existing.isPresent()) {
            if (sameBallot(phase.getKind(), existing.get().getPayload(), payload)) {
                return new SubmitResult(views.build(room, me, now), false);
            }
        }
        // 병합된 자리의 과거 표는 그대로 두고 현재 대표 자리의 표만 저장한다.
        Ballot own = null;
        for (Ballot ballot : ballots.findByPhaseIdOrderBySubmittedAtAscIdAsc(phase.getId())) {
            if (ballot.getParticipantId().equals(me.getId())) {
                own = ballot;
                break;
            }
        }
        if (own == null) {
            ballots.saveAndFlush(new Ballot(room.getId(), phase.getId(), me, payload, now));
        } else {
            own.revise(payload, now, me.getNickname());
            ballots.saveAndFlush(own);
        }
        room.touchActivity(now);
        room.changeVersion();
        guestService.touch(actor.guestId());
        if (allSubmitted(room, phase)) {
            closePhase(room, phase, now);
        }
        return new SubmitResult(views.build(room, me, now), existing.isEmpty());
    }

    /** 방장 조기 마감. 한 표 이상 있어야 한다. */
    @Transactional
    public RoomView closeEarly(Actor actor, String code, String phaseIdText, boolean confirm) {
        BattleRoom room = access.lock(code);
        Participant me = access.requireHost(room, actor);
        RoomPhase phase = requireOpenPhase(room, phaseIdText);
        if (!confirm) throw RoomAccess.invalid("confirm", "마감을 확인해 주세요.");
        if (effectiveBallots(room, phase).isEmpty()) {
            throw new ApiException(HttpStatus.CONFLICT, "NO_BALLOTS", "한 표 이상 들어와야 마감할 수 있어요.");
        }
        Instant now = now();
        closePhase(room, phase, now);
        room.touchActivity(now);
        guestService.touch(actor.guestId());
        return views.build(room, me, now);
    }

    /**
     * 계정 가져오기 등으로 인원이 바뀐 뒤, 전원 확정 상태면 즉시 마감한다.
     * 호출자는 이미 방을 잠근 상태여야 한다.
     */
    public void closeIfComplete(BattleRoom room, Instant now) {
        phases.findFirstByRoomIdAndClosedAtIsNullOrderByIdDesc(room.getId())
                .filter(ph -> allSubmitted(room, ph))
                .ifPresent(ph -> closePhase(room, ph, now));
    }

    // ================================================================ 방장 진행

    /** 빈 제안: 이전 표를 지우지 않고 제안 차수 +1로 다시 연다. */
    @Transactional
    public RoomView retrySuggestions(Actor actor, String code) {
        BattleRoom room = access.lock(code);
        Participant me = access.requireHost(room, actor);
        RoomAccess.requireState(room, RoomState.NO_SUGGESTIONS);
        Instant now = now();
        int attempt = phases.findFirstByRoomIdAndKindOrderByAttemptDesc(room.getId(), PhaseKind.SUGGEST)
                .map(RoomPhase::getAttempt).orElse(0) + 1;
        List<Long> candidates = roomMenus.findByRoomIdOrderByPosition(room.getId()).stream().map(RoomMenu::getId).toList();
        phases.saveAndFlush(new RoomPhase(room.getId(), PhaseKind.SUGGEST, attempt, payloads.write(candidates), now));
        room.changeState(RoomState.SUGGEST);
        room.touchActivity(now);
        guestService.touch(actor.guestId());
        return views.build(room, me, now);
    }

    /** 빈 제안: 결정 없이 종료. */
    @Transactional
    public RoomView endWithoutDecision(Actor actor, String code) {
        BattleRoom room = access.lock(code);
        Participant me = access.requireHost(room, actor);
        RoomAccess.requireState(room, RoomState.NO_SUGGESTIONS);
        Instant now = now();
        room.close(CloseReason.NO_SUGGESTIONS, now);
        room.touchActivity(now);
        guestService.touch(actor.guestId());
        return views.build(room, me, now);
    }

    /**
     * 방식 투표·결선(60초)·재추천 투표(30초) 기한 (명세 §9.3, §9.4). 표가 하나도 없어도 마감한다.
     * 호출자(RoomTimerService)가 방을 잠근 상태여야 한다.
     */
    public void onDue(BattleRoom room, Instant now) {
        if (room.getPhaseDueAt() == null || room.getPhaseDueAt().isAfter(now)) return;
        Optional<RoomPhase> open = phases.findFirstByRoomIdAndClosedAtIsNullOrderByIdDesc(room.getId())
                .filter(ph -> ph.getKind() == PhaseKind.METHOD || ph.getKind() == PhaseKind.MAJORITY
                        || ph.getKind() == PhaseKind.RETRY);
        if (open.isPresent()) closePhase(room, open.get(), now);
        else room.setPhaseDueAt(null);
    }

    /** 기한이 있는 투표 상태. 이 상태의 기한은 VotingService.onDue가, 나머지는 GameService가 처리한다. */
    public static boolean isTimedVote(RoomState state) {
        return state == RoomState.CHOOSE || state == RoomState.MAJORITY || state == RoomState.FAILED;
    }

    // ================================================================ 조회

    /** 1차 메뉴 검색: 방 후보 + 카탈로그(별칭 포함). 20건 페이지. */
    @Transactional(readOnly = true)
    public CatalogView catalog(Actor actor, String code, String q, int page) {
        BattleRoom room = access.find(code);
        access.requireSeat(room, actor);
        int p = Math.max(0, page);
        List<RoomMenu> inRoom = roomMenus.findByRoomIdOrderByPosition(room.getId());
        String key = q == null ? "" : MenuKeys.normalize(q);
        Map<String, RoomMenu> roomByKey = new LinkedHashMap<>();
        inRoom.forEach(m -> roomByKey.put(m.getNameKey(), m));
        Set<String> roomKeys = roomByKey.keySet();
        List<CatalogView.Item> items = new ArrayList<>();
        Set<String> listed = new HashSet<>();
        if (!key.isEmpty()) {
            // 카탈로그 순서(정확히 일치·별칭 → 앞부분 → 포함, CatalogQuery.search)를 따르고,
            // 방에 이미 있는 메뉴(그리드 카드·펼치기 후보 포함)는 방 메뉴로 보여 준다.
            for (MenuCatalog.Found menu : menuCatalog.search(key, CATALOG_SEARCH_LIMIT)) {
                RoomMenu existing = roomByKey.get(menu.canonicalKey());
                if (!listed.add(menu.canonicalKey())) continue;
                items.add(existing != null ? roomItem(existing)
                        : new CatalogView.Item(null, menu.name(), menu.nameEn(), menu.category().name(), false));
            }
        }
        // 카탈로그 검색에 안 걸리는 방 메뉴(CSV·직접 추가·영문명 일치)는 뒤에
        for (RoomMenu m : inRoom) {
            if ((key.isEmpty() || matches(m, key)) && listed.add(m.getNameKey())) items.add(roomItem(m));
        }
        boolean exact = !key.isEmpty() && (roomKeys.contains(key) || menuCatalog.resolve(key).isPresent()
                || inRoom.stream().anyMatch(m -> m.getNameEn() != null && MenuKeys.normalize(m.getNameEn()).equals(key)));
        int from = Math.min(p * CATALOG_PAGE, items.size());
        int to = Math.min(from + CATALOG_PAGE, items.size());
        return new CatalogView(items.subList(from, to), p, to < items.size(), exact);
    }

    /** 결과·결정 과정. 당시 참여자 전용. */
    @Transactional(readOnly = true)
    public ResultView result(Actor actor, String code) {
        BattleRoom room = access.find(code);
        access.requireSeat(room, actor);
        Map<Long, RoomMenu> byId = new HashMap<>();
        roomMenus.findByRoomIdOrderByPosition(room.getId()).forEach(m -> byId.put(m.getId(), m));

        ResultView.Suggest suggest = closedPhase(room, PhaseKind.SUGGEST).map(ph -> {
            Payloads.Outcome o = payloads.read(ph.getOutcome(), Payloads.Outcome.class);
            return new ResultView.Suggest(o.submitted(), o.members(), o.next().stream()
                    .map(id -> counted(byId.get(id), o.counts().getOrDefault(id, 0))).toList());
        }).orElse(null);

        ResultView.Veto veto = closedPhase(room, PhaseKind.VETO).map(ph -> {
            Payloads.Outcome o = payloads.read(ph.getOutcome(), Payloads.Outcome.class);
            List<Long> candidates = payloads.readIds(ph.getCandidates());
            Set<Long> survivors = new HashSet<>(o.next());
            List<ResultView.MenuRef> alive = new ArrayList<>();
            List<ResultView.Excluded> excluded = new ArrayList<>();
            for (Long id : candidates) {
                RoomMenu m = byId.get(id);
                if (survivors.contains(id)) {
                    alive.add(new ResultView.MenuRef(id.toString(), m.getName(), m.getNameEn()));
                } else {
                    Map<String, List<String>> r = o.reasons().getOrDefault(id, Map.of());
                    Map<String, ResultView.ReasonGroup> groups = new LinkedHashMap<>();
                    for (VetoReason reason : VetoReason.values()) {
                        List<String> names = r.getOrDefault(reason.name(), List.of());
                        groups.put(reason.name(), new ResultView.ReasonGroup(names.size(), List.of()));
                    }
                    excluded.add(new ResultView.Excluded(id.toString(), m.getName(), m.getNameEn(), groups));
                }
            }
            return new ResultView.Veto(o.submitted(), o.members(), alive, excluded);
        }).orElse(null);

        ResultView.Majority majority = closedPhase(room, PhaseKind.MAJORITY).map(ph -> {
            Payloads.Outcome o = payloads.read(ph.getOutcome(), Payloads.Outcome.class);
            List<ResultView.Counted> counts = payloads.readIds(ph.getCandidates()).stream()
                    .map(id -> counted(byId.get(id), o.counts().getOrDefault(id, 0))).toList();
            return new ResultView.Majority(o.submitted(), o.members(), counts,
                    o.next().stream().map(String::valueOf).toList());
        }).orElse(null);

        Optional<Payloads.Outcome> vetoOutcome = closedPhase(room, PhaseKind.VETO)
                .map(ph -> payloads.read(ph.getOutcome(), Payloads.Outcome.class));
        ResultView.Decision decision = decisions.findById(room.getId()).map(d -> {
            RoomMenu m = byId.get(d.getRoomMenuId());
            String gameType = games.findById(room.getId()).map(RoomGame::getGameType).orElse(null);
            return vetoOutcome.flatMap(o -> o.familyOf(m.getId()))
                    .map(f -> new ResultView.Decision(m.getId().toString(), f.name(), f.nameEn(), d.getMethod(), gameType,
                            f.menuIds().stream().map(String::valueOf).toList()))
                    .orElse(new ResultView.Decision(m.getId().toString(), m.getName(), m.getNameEn(), d.getMethod(),
                            gameType, List.of(m.getId().toString())));
        }).orElse(null);

        ResultView.Game game = games.findById(room.getId())
                .filter(g -> room.getState() == RoomState.CLOSED && g.getGameType() != null)
                .map(g -> gameSummary(g, byId)).orElse(null);

        ResultView.Majority recommendation = closedPhase(room, PhaseKind.RECOMMEND).map(ph -> {
            Payloads.Outcome outcome = payloads.read(ph.getOutcome(), Payloads.Outcome.class);
            List<ResultView.Counted> counts = new ArrayList<>();
            for (Long id : payloads.readIds(ph.getCandidates()))
                counts.add(counted(byId.get(id), outcome.counts().getOrDefault(id, 0)));
            return new ResultView.Majority(outcome.submitted(), outcome.members(), counts,
                    outcome.next().stream().map(String::valueOf).toList());
        }).orElse(null);
        return new ResultView(room.getState().name(), room.getCloseReason(), decision, suggest, veto, majority, game,
                recommendation, results.of(room).orElse(null));
    }

    private ResultView.Game gameSummary(RoomGame g, Map<Long, RoomMenu> byId) {
        GameState st = payloads.read(g.getResult(), GameState.class);
        List<ResultView.Counted> supports = st.supports() == null ? List.of() : st.supports().entrySet().stream()
                .map(e -> counted(byId.get(e.getKey()), e.getValue())).toList();
        List<ResultView.Team> teams = st.five() == null ? List.of() : st.five().teams().stream().map(t -> {
            RoomMenu m = byId.get(t.menuId());
            return new ResultView.Team(m.getId().toString(), m.getName(), m.getNameEn(), t.avgErrorMs(), t.validCount(),
                    t.players().stream().map(p -> new ResultView.Player(p.nickname(), p.errorMs())).toList());
        }).toList();
        return new ResultView.Game(g.getGameType(), st.via(), supports,
                st.five() == null ? null : st.five().outcome(), teams,
                st.ladder() == null || st.ladder().start() == null ? null : st.ladder().start() + 1,
                st.ladder() == null ? null : st.ladder().bottoms().size());
    }

    // ================================================================ 단계 마감과 전이

    private void closePhase(BattleRoom room, RoomPhase phase, Instant now) {
        Map<Long, Ballot> effective = effectiveBallots(room, phase);
        int members = participants.findActiveByRoomId(room.getId()).size();
        List<Long> candidates = payloads.readIds(phase.getCandidates());
        room.setPhaseDueAt(null);

        switch (phase.getKind()) {
            case SUGGEST -> {
                Map<Long, Integer> counts = new HashMap<>();
                for (Ballot b : effective.values()) {
                    for (Long id : payloads.read(b.getPayload(), Payloads.Suggest.class).menuIds()) {
                        counts.merge(id, 1, Integer::sum);
                    }
                }
                // 합집합을 방 메뉴 순서(position)대로. 직접 추가한 메뉴도 포함된다.
                List<Long> union = roomMenus.findByRoomIdOrderByPosition(room.getId()).stream()
                        .map(RoomMenu::getId).filter(counts::containsKey).toList();
                phase.close(payloads.write(new Payloads.Outcome(effective.size(), members, counts, Map.of(), union)), now);
                if (union.isEmpty()) {
                    room.changeState(RoomState.NO_SUGGESTIONS);
                } else {
                    phases.save(new RoomPhase(room.getId(), PhaseKind.VETO, 1, payloads.write(union), now));
                    room.changeState(RoomState.VETO);
                }
            }
            case VETO -> {
                Map<Long, Map<String, List<String>>> reasons = new HashMap<>();
                Map<Long, Set<Long>> dislikers = new HashMap<>();
                Map<Long, Set<Long>> excluders = new HashMap<>();
                for (Map.Entry<Long, Ballot> e : effective.entrySet()) {
                    Ballot b = e.getValue();
                    for (Payloads.VetoEntry v : payloads.read(b.getPayload(), Payloads.Veto.class).vetoes()) {
                        reasons.computeIfAbsent(v.menuId(), k -> new LinkedHashMap<>())
                                .computeIfAbsent(v.reason(), k -> new ArrayList<>())
                                .add(b.getNicknameSnapshot());
                        (VetoReason.CANNOT_EAT.name().equals(v.reason()) ? excluders : dislikers)
                                .computeIfAbsent(v.menuId(), k -> new HashSet<>()).add(e.getKey());
                    }
                }
                Map<Long, RoomMenu> byId = new HashMap<>();
                roomMenus.findByRoomIdOrderByPosition(room.getId()).forEach(m -> byId.put(m.getId(), m));
                FamilyTally.Result tally = FamilyTally.tally(
                        candidates.stream().map(id -> new FamilyTally.Candidate(id, byId.get(id).getFamilyKey(), byId.get(id).getNameKey())).toList(),
                        suggesters(room), dislikers, excluders);
                Map<Long, Integer> scores = new LinkedHashMap<>();
                tally.menus().forEach(m -> scores.put(m.menuId(), m.score()));
                List<Payloads.FamilyOutcome> families = tally.families().stream()
                        .map(f -> familyOutcome(f, byId)).toList();
                List<String> top = tally.top().stream().map(FamilyTally.FamilyScore::key).toList();
                phase.close(payloads.write(new Payloads.Outcome(effective.size(), members, scores, reasons,
                        tally.validMenuIds(), families, top, null)), now);
                if (tally.top().isEmpty()) {
                    // 실패: 재추천 여부를 전원이 30초 안에 정한다 (명세 §9.4)
                    openTieVote(room, PhaseKind.RETRY, RoomState.FAILED, candidates, now);
                } else if (tally.top().size() == 1) {
                    FamilyTally.FamilyScore winner = tally.top().get(0);
                    decide(room, winner.representative(),
                            winner.single() ? DecisionMethod.VETO_SINGLE : DecisionMethod.FAMILY, now);
                } else {
                    openTieVote(room, PhaseKind.METHOD, RoomState.CHOOSE,
                            tally.top().stream().map(FamilyTally.FamilyScore::representative).toList(), now);
                }
            }
            case METHOD -> {
                Map<String, Integer> votes = new LinkedHashMap<>();
                METHODS.forEach(m -> votes.put(m, 0));
                for (Ballot b : effective.values()) {
                    votes.merge(payloads.read(b.getPayload(), Payloads.Method.class).method(), 1, Integer::sum);
                }
                String chosen = null;
                int best = 0;
                for (String m : METHODS) {             // 동률이면 앞선 방식이 남는다
                    if (votes.get(m) > best) {
                        best = votes.get(m);
                        chosen = m;
                    }
                }
                phase.close(payloads.write(new Payloads.Outcome(effective.size(), members, Map.of(), Map.of(),
                        candidates, null, chosen == null ? List.of() : List.of(chosen), votes)), now);
                if (chosen == null || chosen.equals("END")) {
                    room.close(CloseReason.TIE_ENDED, now);   // 0표도 공동 종료
                } else if (chosen.equals("REVOTE")) {
                    openTieVote(room, PhaseKind.MAJORITY, RoomState.MAJORITY, candidates, now);
                } else {
                    gameService.openUniformRoulette(room, candidates, GameState.ORIGIN_TIE, now);
                }
            }
            case RETRY -> {
                // 유효 득표 동률이면 재추천 우선, 0표면 미결정 종료 (명세 §9.4, flow.retry_vote)
                Map<String, Integer> votes = new LinkedHashMap<>();
                RETRY_CHOICES.forEach(m -> votes.put(m, 0));
                for (Ballot b : effective.values()) {
                    votes.merge(payloads.read(b.getPayload(), Payloads.Method.class).method(), 1, Integer::sum);
                }
                boolean retry = votes.get("RETRY") > 0 && votes.get("RETRY") >= votes.get("END");
                phase.close(payloads.write(new Payloads.Outcome(effective.size(), members, Map.of(), Map.of(),
                        candidates, null, List.of(retry ? "RETRY" : "END"), votes)), now);
                room.setPhaseDueAt(null);
                if (!retry) {
                    room.close(CloseReason.ALL_VETOED, now);
                } else {
                    RoomPhase reasons = phases.saveAndFlush(new RoomPhase(room.getId(), PhaseKind.REASONS, 1,
                            payloads.write(candidates), now));
                    room.changeState(RoomState.REASONS);
                    // 질문받은 사람이 없으면 기다릴 것이 없다: 바로 계산한다
                    if (recommendations.askedSeats(room).isEmpty()) closePhase(room, reasons, now);
                }
            }
            case REASONS -> {
                RecommendationService.Generated generated = recommendations.generate(room, effective);
                phase.close(payloads.write(new Payloads.Outcome(effective.size(), members, Map.of(), Map.of(),
                        generated.ids(), null, null, null, generated.recommendation())), now);
                if (generated.ids().isEmpty()) {
                    room.close(RecommendationService.STATUS_ERROR.equals(generated.recommendation().status())
                            ? CloseReason.RECOMMENDATION_ERROR : CloseReason.RECOMMENDATION_FAILED, now);
                } else {
                    phases.save(new RoomPhase(room.getId(), PhaseKind.RECOMMEND, 1, payloads.write(generated.ids()), now));
                    room.changeState(RoomState.RECOMMEND);
                }
            }
            case RECOMMEND -> {
                // 최종 수용 판정 (명세 §10.6): 전원 수용 앞 2개(이름순), 없으면 상위 2개, 0표 제외. 재추천 반복 없음.
                Map<Long, RoomMenu> byId = new HashMap<>();
                roomMenus.findByRoomIdOrderByPosition(room.getId()).forEach(m -> byId.put(m.getId(), m));
                Map<Long, List<Long>> votes = new HashMap<>();
                effective.forEach((seat, b) -> votes.put(seat, payloads.read(b.getPayload(), Payloads.Suggest.class).menuIds()));
                Acceptance.Result accepted = Acceptance.decide(candidates, votes, members,
                        id -> byId.get(id).getName(), id -> byId.get(id).getNameKey());
                phase.close(payloads.write(new Payloads.Outcome(effective.size(), members, accepted.counts(), Map.of(),
                        accepted.selected(), null, List.of(accepted.status().name()), null)), now);
                room.close(accepted.selected().isEmpty() ? CloseReason.RECOMMENDATION_FAILED : CloseReason.RECOMMENDED, now);
            }
            case MAJORITY -> {
                // 결선: 공동 최고 계열 중 하나. 재동점이면 그 계열들 사이 균등 룰렛 1회, 0표면 공동 종료 (명세 §9.3)
                Map<Long, Integer> counts = new HashMap<>();
                for (Ballot b : effective.values()) {
                    counts.merge(payloads.read(b.getPayload(), Payloads.Majority.class).menuId(), 1, Integer::sum);
                }
                int top = counts.values().stream().max(Integer::compare).orElse(0);
                List<Long> winners = candidates.stream().filter(id -> counts.getOrDefault(id, 0) == top && top > 0).toList();
                phase.close(payloads.write(new Payloads.Outcome(effective.size(), members, counts, Map.of(), winners)), now);
                if (winners.isEmpty()) {
                    room.close(CloseReason.TIE_ENDED, now);
                } else if (winners.size() == 1) {
                    decide(room, winners.get(0), DecisionMethod.MAJORITY, now);
                } else {
                    gameService.openUniformRoulette(room, winners, GameState.ORIGIN_RUNOFF, now);
                }
            }
        }
        phases.flush();
    }

    /** 기한이 있는 투표 단계를 연다: 방식 투표·결선 60초, 재추천 여부 30초. 전원이 내면 기한 전에 바로 마감한다. */
    private void openTieVote(BattleRoom room, PhaseKind kind, RoomState state, List<Long> candidates, Instant now) {
        int attempt = phases.findFirstByRoomIdAndKindOrderByAttemptDesc(room.getId(), kind)
                .map(RoomPhase::getAttempt).orElse(0) + 1;
        phases.save(new RoomPhase(room.getId(), kind, attempt, payloads.write(candidates), now));
        room.setPhaseDueAt(now.plusSeconds(kind == PhaseKind.RETRY ? RETRY_VOTE_SECONDS : TIE_VOTE_SECONDS));
        room.changeState(state);
    }

    /** 마지막 제안 단계에서 메뉴별 제안자(대표 자리 ID). */
    private Map<Long, Set<Long>> suggesters(BattleRoom room) {
        Map<Long, Set<Long>> result = new HashMap<>();
        closedPhase(room, PhaseKind.SUGGEST).ifPresent(ph -> effectiveBallots(room, ph).forEach((seat, b) -> {
            for (Long id : payloads.read(b.getPayload(), Payloads.Suggest.class).menuIds()) {
                result.computeIfAbsent(id, k -> new HashSet<>()).add(seat);
            }
        }));
        return result;
    }

    private Payloads.FamilyOutcome familyOutcome(FamilyTally.FamilyScore f, Map<Long, RoomMenu> byId) {
        RoomMenu rep = byId.get(f.representative());
        FamilyNames.Name name = familyNames.of(f.key(), f.single(), rep);
        String en = name.en() == null ? rep.getNameEn() : name.en();
        return new Payloads.FamilyOutcome(f.key(), name.ko(), en, f.representative(), f.menuIds(),
                f.support(), f.dislike(), f.net());
    }

    private void decide(BattleRoom room, Long roomMenuId, DecisionMethod method, Instant now) {
        decisions.save(new RoomDecision(room.getId(), roomMenuId, method.name(), now));
        room.close(CloseReason.DECIDED, now);
    }

    // ================================================================ 입력 정규화

    private Payloads.Suggest normalizeSuggest(BattleRoom room, BallotInput input) {
        List<BallotInput.MenuChoice> choices = input.menus() == null ? List.of() : input.menus();
        if (choices.size() > MAX_SUGGESTIONS) {
            throw RoomAccess.invalid("menus", "메뉴는 최대 " + MAX_SUGGESTIONS + "개까지 고를 수 있어요.");
        }
        Map<Long, RoomMenu> roomById = new HashMap<>();
        roomMenus.findByRoomIdOrderByPosition(room.getId()).forEach(m -> roomById.put(m.getId(), m));
        TreeSet<Long> ids = new TreeSet<>();
        Set<String> expandFamilies = new HashSet<>();
        for (BallotInput.MenuChoice c : choices) {
            if (c == null) throw RoomAccess.invalid("menus", "메뉴를 다시 골라 주세요.");
            RoomMenu menu;
            if (c.menuId() != null) {
                menu = roomById.get(parseId(c.menuId(), "menus"));
                if (menu == null) throw RoomAccess.invalid("menus", "이 방의 메뉴가 아니에요.");
            } else {
                menu = resolveCustom(room, c.customName(), c.category());
            }
            if (!ids.add(menu.getId())) throw RoomAccess.invalid("menus", "같은 메뉴를 두 번 고를 수 없어요.");
            // 펼치기 후보는 계열마다 하나만 (명세 §6.5). 검색 전용·CSV·직접 추가에는 이 제한을 걸지 않는다.
            if (menu.getExpandOrder() != null && !expandFamilies.add(menu.getFamilyKey())) {
                throw RoomAccess.invalid("menus", "펼친 메뉴 중에서는 한 가지만 고를 수 있어요.");
            }
        }
        return new Payloads.Suggest(List.copyOf(ids));
    }

    /**
     * 직접 입력한 이름을 방 메뉴로 바꾼다. 카탈로그 이름·별칭과 정확히 같으면 그 카탈로그 메뉴(CatalogQuery.resolve),
     * 없으면 이 방에만 있는 직접 추가 메뉴(origin CUSTOM)로 만든다. 공용 menu 테이블에는 등록하지 않는다 (CONTRACT §3.5).
     * 방 잠금 안에서 표 저장과 같은 트랜잭션으로 원자적으로 저장된다.
     */
    private RoomMenu resolveCustom(BattleRoom room, String rawName, String rawCategory) {
        String name = TextRules.clean(rawName, 1, 60);
        if (name == null) throw RoomAccess.invalid("customName", "메뉴 이름은 1–60자로 입력해 주세요.");
        String key = MenuKeys.normalize(name);
        Optional<MenuCatalog.Found> catalog = menuCatalog.resolve(name);
        String nameKey = catalog.map(MenuCatalog.Found::canonicalKey).orElse(key);

        Optional<RoomMenu> existing = roomMenus.findByRoomIdAndNameKey(room.getId(), nameKey);
        if (existing.isPresent()) return existing.get();

        int position = roomMenus.maxPosition(room.getId()) + 1;
        if (catalog.isPresent()) {
            MenuCatalog.Found c = catalog.get();
            return roomMenus.saveAndFlush(RoomMenu.catalogPick(room.getId(), c.canonicalKey(), c.name(), c.nameEn(),
                    c.category(), c.menuId(), position, c.familyKey()));
        }
        MenuCategory category;
        try {
            category = MenuCategory.valueOf(rawCategory == null ? "" : rawCategory);
        } catch (IllegalArgumentException e) {
            throw RoomAccess.invalid("category", "분류를 골라 주세요.");
        }
        return roomMenus.saveAndFlush(RoomMenu.custom(room.getId(), key, name, category, position));
    }

    private Payloads.Veto normalizeVeto(BattleRoom room, Participant me, RoomPhase phase, BallotInput input) {
        List<Long> ownSuggestions = List.of();
        Optional<RoomPhase> suggestion = closedPhase(room, PhaseKind.SUGGEST);
        if (suggestion.isPresent()) {
            Ballot own = effectiveBallots(room, suggestion.get()).get(me.getId());
            if (own != null) ownSuggestions = payloads.read(own.getPayload(), Payloads.Suggest.class).menuIds();
        }
        List<BallotInput.VetoChoice> choices = input.vetoes() == null ? List.of() : input.vetoes();
        Set<Long> candidates = new HashSet<>(payloads.readIds(phase.getCandidates()));
        TreeMap<Long, String> byMenu = new TreeMap<>();
        for (BallotInput.VetoChoice c : choices) {
            if (c == null) throw RoomAccess.invalid("vetoes", "뺄 메뉴를 다시 골라 주세요.");
            Long id = parseId(c.menuId(), "vetoes");
            if (!candidates.contains(id)) throw RoomAccess.invalid("vetoes", "2차 후보가 아닌 메뉴예요.");
            if (ownSuggestions.contains(id)) throw RoomAccess.invalid("vetoes", "직접 제안한 메뉴는 제외할 수 없어요.");
            VetoReason reason;
            try {
                reason = VetoReason.valueOf(c.reason() == null ? "" : c.reason());
            } catch (IllegalArgumentException e) {
                throw RoomAccess.invalid("vetoes", "빼는 이유를 골라 주세요.");
            }
            if (byMenu.put(id, reason.name()) != null) {
                throw RoomAccess.invalid("vetoes", "메뉴마다 이유는 하나만 고를 수 있어요.");
            }
        }
        return new Payloads.Veto(byMenu.entrySet().stream()
                .map(e -> new Payloads.VetoEntry(e.getKey(), e.getValue())).toList());
    }

    private Payloads.Suggest normalizeRecommendation(RoomPhase phase, BallotInput input) {
        Set<Long> allowed = new HashSet<>(payloads.readIds(phase.getCandidates()));
        Set<Long> selected = new TreeSet<>();
        if (input.recommendationIds() != null) {
            for (String value : input.recommendationIds()) {
                Long id = parseId(value, "recommendationIds");
                if (!allowed.contains(id) || !selected.add(id))
                    throw RoomAccess.invalid("recommendationIds", "추천 후보를 중복 없이 골라 주세요.");
            }
        }
        return new Payloads.Suggest(List.copyOf(selected));
    }

    private Payloads.Method normalizeMethod(BallotInput input, List<String> allowed) {
        if (input.method() == null || !allowed.contains(input.method())) {
            throw RoomAccess.invalid("method", "결정 방식을 골라 주세요.");
        }
        return new Payloads.Method(input.method());
    }

    private Payloads.Majority normalizeMajority(RoomPhase phase, BallotInput input) {
        Long id = parseId(input.menuId(), "menuId");
        if (!payloads.readIds(phase.getCandidates()).contains(id)) {
            throw RoomAccess.invalid("menuId", "후보 중에서 골라 주세요.");
        }
        return new Payloads.Majority(id);
    }

    // ================================================================ 내부 도우미

    private RoomPhase requireOpenPhase(BattleRoom room, String phaseIdText) {
        Long phaseId = parseId(phaseIdText, "phaseId");
        RoomPhase open = phases.findFirstByRoomIdAndClosedAtIsNullOrderByIdDesc(room.getId()).orElse(null);
        if (open == null || !open.getId().equals(phaseId)) {
            throw new ApiException(HttpStatus.CONFLICT, "PHASE_CLOSED", "이미 마감된 단계예요. 새로고침해 주세요.");
        }
        return open;
    }

    private Map<Long, Ballot> effectiveBallots(BattleRoom room, RoomPhase phase) {
        List<Participant> all = participants.findByRoomIdOrderById(room.getId());
        Set<Long> active = all.stream().filter(Participant::isActive).map(Participant::getId).collect(Collectors.toSet());
        return Tally.effective(ballots.findByPhaseIdOrderBySubmittedAtAscIdAsc(phase.getId()), all, active);
    }

    private Optional<Ballot> myEffectiveBallot(BattleRoom room, RoomPhase phase, Participant me) {
        return Optional.ofNullable(effectiveBallots(room, phase).get(me.getId()));
    }

    private boolean allSubmitted(BattleRoom room, RoomPhase phase) {
        if (phase.getKind() == PhaseKind.REASONS) {
            // 질문을 받은 사람만 기다린다 (질문 0개인 사람은 낼 것이 없다)
            return effectiveBallots(room, phase).keySet().containsAll(recommendations.askedSeats(room));
        }
        int members = participants.findActiveByRoomId(room.getId()).size();
        return members > 0 && effectiveBallots(room, phase).size() >= members;
    }

    private boolean sameBallot(PhaseKind kind, String a, String b) {
        return switch (kind) {
            case SUGGEST, RECOMMEND -> payloads.read(a, Payloads.Suggest.class).equals(payloads.read(b, Payloads.Suggest.class));
            case VETO -> payloads.read(a, Payloads.Veto.class).equals(payloads.read(b, Payloads.Veto.class));
            case MAJORITY -> payloads.read(a, Payloads.Majority.class).equals(payloads.read(b, Payloads.Majority.class));
            case REASONS -> payloads.read(a, Payloads.ReasonAnswers.class).equals(payloads.read(b, Payloads.ReasonAnswers.class));
            case METHOD, RETRY -> payloads.read(a, Payloads.Method.class).equals(payloads.read(b, Payloads.Method.class));
        };
    }

    private Optional<RoomPhase> closedPhase(BattleRoom room, PhaseKind kind) {
        return phases.findFirstByRoomIdAndKindOrderByAttemptDesc(room.getId(), kind)
                .filter(ph -> ph.getOutcome() != null && !ph.getOutcome().contains("\"aborted\""));
    }

    private Payloads.Outcome lastOutcome(BattleRoom room, PhaseKind kind) {
        return closedPhase(room, kind).map(ph -> payloads.read(ph.getOutcome(), Payloads.Outcome.class))
                .orElseThrow(() -> new ApiException(HttpStatus.CONFLICT, "STATE_CHANGED", "방 상태가 바뀌었어요."));
    }

    private static boolean matches(RoomMenu m, String key) {
        return m.getNameKey().contains(key)
                || MenuKeys.normalize(m.getName()).contains(key)
                || (m.getNameEn() != null && MenuKeys.normalize(m.getNameEn()).contains(key));
    }

    private static CatalogView.Item roomItem(RoomMenu m) {
        return new CatalogView.Item(m.getId().toString(), m.getName(), m.getNameEn(), m.getCategory().name(), true);
    }

    private static ResultView.Counted counted(RoomMenu m, int count) {
        return new ResultView.Counted(m.getId().toString(), m.getName(), m.getNameEn(), count);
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
