package com.todaymeokkit.service;

import com.todaymeokkit.domain.*;
import com.todaymeokkit.repository.*;
import java.util.*;
import org.springframework.stereotype.Service;

/** 최초 실패 후 한 번만 추천. 개인 의견은 서버에서만 결합한다. */
@Service
public class RecommendationService {
    private final FoodFeatures features;
    private final MenuRepository catalog;
    private final RoomMenuRepository roomMenus;
    private final RoomPhaseRepository phases;
    private final BallotRepository ballots;
    private final ParticipantRepository participants;
    private final Payloads payloads;
    private final MenuCatalog menuCatalog;

    public RecommendationService(FoodFeatures features, MenuRepository catalog, RoomMenuRepository roomMenus,
            RoomPhaseRepository phases, BallotRepository ballots, ParticipantRepository participants, Payloads payloads,
            MenuCatalog menuCatalog) {
        this.menuCatalog = menuCatalog;
        this.features = features;
        this.catalog = catalog;
        this.roomMenus = roomMenus;
        this.phases = phases;
        this.ballots = ballots;
        this.participants = participants;
        this.payloads = payloads;
    }

    private Map<Long, Ballot> previous(BattleRoom room, PhaseKind kind) {
        var phase = phases.findFirstByRoomIdAndKindOrderByAttemptDesc(room.getId(), kind);
        if (phase.isEmpty()) return Map.of();
        var all = participants.findByRoomIdOrderById(room.getId());
        Set<Long> active = new HashSet<>();
        for (Participant participant : all) if (participant.isActive()) active.add(participant.getId());
        return Tally.effective(ballots.findByPhaseIdOrderBySubmittedAtAscIdAsc(phase.get().getId()), all, active);
    }

    private List<Long> suggestions(Ballot ballot) {
        if (ballot == null) return List.of();
        return payloads.read(ballot.getPayload(), Payloads.Suggest.class).menuIds();
    }

    private FoodFeatures.Food food(RoomMenu menu) {
        if (menu == null) return null;
        return features.find(menu.getNameKey());
    }

    public List<RoomView.ReasonQuestion> questions(BattleRoom room, Participant me) {
        var suggested = previous(room, PhaseKind.SUGGEST);
        Map<Long, Integer> counts = new HashMap<>();
        for (Ballot ballot : suggested.values()) {
            for (Long id : suggestions(ballot)) counts.merge(id, 1, Integer::sum);
        }
        Map<Long, Integer> scores = new HashMap<>(counts);
        var vetoed = previous(room, PhaseKind.VETO);
        for (Ballot ballot : vetoed.values()) {
            for (var entry : payloads.read(ballot.getPayload(), Payloads.Veto.class).vetoes()) {
                if ("PREFERENCE".equals(entry.reason())) scores.merge(entry.menuId(), -1, Integer::sum);
            }
        }

        List<Long> own = suggestions(suggested.get(me.getId()));
        List<Long> dislikes = new ArrayList<>();
        List<Long> absolute = new ArrayList<>();
        Ballot veto = vetoed.get(me.getId());
        if (veto != null) {
            for (var entry : payloads.read(veto.getPayload(), Payloads.Veto.class).vetoes()) {
                if ("CANNOT_EAT".equals(entry.reason())) absolute.add(entry.menuId());
                else dislikes.add(entry.menuId());
            }
        }
        List<RoomView.ReasonQuestion> questions = new ArrayList<>();
        addQuestion(questions, own, counts, scores, true);
        addQuestion(questions, absolute.isEmpty() ? dislikes : absolute, counts, scores, false);
        return questions;
    }

    private void addQuestion(List<RoomView.ReasonQuestion> output, List<Long> ids, Map<Long,Integer> counts,
            Map<Long,Integer> scores, boolean positive) {
        List<Long> ranked = new ArrayList<>(ids);
        ranked.sort(Comparator.<Long>comparingInt(id -> counts.getOrDefault(id, 0)).reversed()
                .thenComparing(Comparator.<Long>comparingInt(id -> scores.getOrDefault(id, 0)).reversed())
                .thenComparingLong(Long::longValue));
        for (Long id : ranked) {
            RoomMenu menu = roomMenus.findById(id).orElse(null);
            FoodFeatures.Food food = food(menu);
            if (food == null) continue;
            output.add(new RoomView.ReasonQuestion(menu.getId().toString(), menu.getName(), menu.getNameEn(),
                    positive, List.copyOf(food.tags())));
            break;
        }
    }

    public Payloads.Reasons validate(BattleRoom room, Participant me, BallotInput input) {
        Set<String> positive = new LinkedHashSet<>();
        Set<String> negative = new LinkedHashSet<>();
        for (var q : questions(room, me)) {
            if (q.positive()) positive.addAll(q.tags());
            else negative.addAll(q.tags());
        }
        return new Payloads.Reasons(validTags(input.positiveTags(), positive), validTags(input.negativeTags(), negative));
    }

    private List<String> validTags(List<String> input, Set<String> allowed) {
        Set<String> tags = new TreeSet<>();
        if (input != null) {
            for (String tag : input) {
                if (tag == null || !allowed.contains(tag) || !tags.add(tag))
                    throw RoomAccess.invalid("tags", "제시된 특징만 한 번씩 선택해 주세요.");
            }
        }
        return List.copyOf(tags);
    }

    private record Ranked(Menu menu, FoodFeatures.Food food, double score, int directCount) {}

    public List<Long> generate(BattleRoom room, List<Long> failedIds, Map<Long, Ballot> reasonBallots) {
        Map<Long, RoomMenu> byId = new HashMap<>();
        Map<String, RoomMenu> byKey = new HashMap<>();
        for (RoomMenu menu : roomMenus.findByRoomIdOrderByPosition(room.getId())) {
            byId.put(menu.getId(), menu);
            byKey.put(menu.getNameKey(), menu);
        }
        Set<String> failed = new HashSet<>();
        for (Long id : failedIds) {
            RoomMenu menu = byId.get(id);
            if (menu != null) {
                failed.add(menu.getNameKey());
                if (menu.getCatalogMenuId() != null)
                    catalog.findById(menu.getCatalogMenuId()).ifPresent(m -> failed.add(m.getCanonicalKey()));
            }
        }
        var suggested = previous(room, PhaseKind.SUGGEST);
        Set<Long> people = new HashSet<>(suggested.keySet());
        people.addAll(reasonBallots.keySet());
        List<Ranked> ranked = new ArrayList<>();
        for (var food : features.all()) {
            if (failed.contains(food.key()) || food.tags().isEmpty()) continue;
            Menu menu = catalog.findByCanonicalKey(food.key()).orElse(null);
            if (menu == null) continue;
            double total = 0;
            double positiveTotal = 0;
            int directCount = 0;
            for (Long person : people) {
                Ballot ballot = reasonBallots.get(person);
                var reasons = ballot == null ? new Payloads.Reasons(List.of(), List.of())
                        : payloads.read(ballot.getPayload(), Payloads.Reasons.class);
                Set<String> positive = new HashSet<>(reasons.positive());
                Set<String> negative = new HashSet<>(reasons.negative());
                double p = FoodFeatures.overlap(positive, food.tags());
                if (positive.isEmpty()) {
                    for (Long id : suggestions(suggested.get(person))) {
                        var priorFood = food(byId.get(id));
                        if (priorFood != null) p = Math.max(p, 0.5 * FoodFeatures.similarity(priorFood.tags(), food.tags()));
                    }
                } else if (p > 0) directCount++;
                positiveTotal += p;
                total += p - 2 * FoodFeatures.overlap(negative, food.tags());
            }
            if (total >= 0 && positiveTotal > 0) ranked.add(new Ranked(menu, food, total, directCount));
        }
        ranked.sort(Comparator.comparingDouble(Ranked::score).reversed()
                .thenComparing(Comparator.comparingInt(Ranked::directCount).reversed())
                .thenComparing(r -> r.menu().getCanonicalKey()));
        Map<String,Integer> families = new HashMap<>();
        List<Long> result = new ArrayList<>();
        int position = roomMenus.maxPosition(room.getId());
        for (Ranked item : ranked) {
            String family = item.food().family();
            if (families.getOrDefault(family, 0) >= 2) continue;
            RoomMenu menu = byKey.get(item.food().key());
            if (menu == null) {
                menu = roomMenus.saveAndFlush(RoomMenu.fromCatalog(room.getId(), item.menu(), MenuOrigin.CATALOG, ++position,
                        menuCatalog.familyKey(item.menu().getCanonicalKey())));
            }
            result.add(menu.getId());
            families.merge(family, 1, Integer::sum);
            if (result.size() == 9) break;
        }
        return result;
    }
}
