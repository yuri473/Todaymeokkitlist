package com.todaymeokkit.service;

import com.todaymeokkit.catalog.CatalogQuery;
import com.todaymeokkit.catalog.CatalogSnapshot;
import com.todaymeokkit.catalog.DisplayCategory;
import com.todaymeokkit.catalog.CatalogSnapshot.ReasonOption;
import com.todaymeokkit.catalog.CatalogSnapshot.VetoEffect;
import com.todaymeokkit.domain.*;
import com.todaymeokkit.repository.*;
import java.util.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

/**
 * 최초 실패 뒤 한 번만 하는 이유 질문과 재추천 (명세 §10.2~10.4).
 * 계산은 {@link Recommender}(참조 구현 이식)가 하고, 여기서는 방 메뉴 ID ↔ catalog_key를 잇는다.
 * 추천 입력은 표준 카탈로그 메뉴만 쓴다: 직접 추가·카탈로그에 없는 CSV 메뉴는 이유 데이터가 없으므로
 * 질문을 만들지 않고 추천 신호에서도 빠진다 (§10.2 "허위 질문 금지", §10.4 [개발]).
 * 개인 응답은 서버에서만 결합하고 화면에는 내 질문만 보낸다.
 */
@Service
public class RecommendationService {
    private static final Logger log = LoggerFactory.getLogger(RecommendationService.class);

    public static final String STATUS_ERROR = "ERROR";
    public static final String OPINION_PROPOSAL = "PROPOSAL";
    public static final String OPINION_DISLIKE = "DISLIKE";
    public static final String OPINION_EXCLUDE = "EXCLUDE";

    private final ObjectProvider<CatalogQuery> catalog;
    private final MenuRepository menus;
    private final RoomMenuRepository roomMenus;
    private final RoomPhaseRepository phases;
    private final BallotRepository ballots;
    private final ParticipantRepository participants;
    private final Payloads payloads;
    private volatile Cached cached;

    private record Cached(CatalogSnapshot snapshot, Recommender recommender) {}

    public RecommendationService(ObjectProvider<CatalogQuery> catalog, MenuRepository menus, RoomMenuRepository roomMenus,
            RoomPhaseRepository phases, BallotRepository ballots, ParticipantRepository participants, Payloads payloads) {
        this.catalog = catalog;
        this.menus = menus;
        this.roomMenus = roomMenus;
        this.phases = phases;
        this.ballots = ballots;
        this.participants = participants;
        this.payloads = payloads;
    }

    /** 카탈로그가 없으면(app.catalog.source=none) 이유 데이터도 없으므로 질문·추천을 만들지 않는다. */
    private Optional<Cached> engine() {
        CatalogQuery query = catalog.getIfAvailable();
        if (query == null) return Optional.empty();
        CatalogSnapshot snapshot = query.snapshot();
        Cached c = cached;
        if (c == null || c.snapshot() != snapshot) {
            c = new Cached(snapshot, new Recommender(snapshot, false));
            cached = c;
        }
        return Optional.of(c);
    }

    // ================================================================ 방 → 참조 입력

    /** 방의 추천 입력. 사람 id는 참가자 id 문자열. */
    private record Room(Cached engine, List<Recommender.Person> people, Map<Long, String> keyById,
                        Map<String, Long> idByKey, Map<String, Integer> counts) {
        Recommender.Person person(Participant p) {
            String id = p.getId().toString();
            return people.stream().filter(x -> x.id().equals(id)).findFirst().orElseThrow();
        }
    }

    private Map<Long, Ballot> effective(BattleRoom room, PhaseKind kind) {
        var phase = phases.findFirstByRoomIdAndKindOrderByAttemptDesc(room.getId(), kind);
        if (phase.isEmpty()) return Map.of();
        var all = participants.findByRoomIdOrderById(room.getId());
        Set<Long> active = new HashSet<>();
        for (Participant participant : all) if (participant.isActive()) active.add(participant.getId());
        return Tally.effective(ballots.findByPhaseIdOrderBySubmittedAtAscIdAsc(phase.get().getId()), all, active);
    }

    private Optional<Room> room(BattleRoom room, Map<Long, Ballot> reasonBallots) {
        Optional<Cached> engine = engine();
        if (engine.isEmpty()) return Optional.empty();
        CatalogSnapshot snapshot = engine.get().snapshot();
        Map<Long, String> keyById = new HashMap<>();
        Map<String, Long> idByKey = new HashMap<>();
        for (RoomMenu m : roomMenus.findByRoomIdOrderByPosition(room.getId())) {
            if (m.getOrigin() == MenuOrigin.CUSTOM) continue;
            snapshot.menu(m.getNameKey()).filter(CatalogSnapshot.Menu::active).ifPresent(c -> {
                keyById.put(m.getId(), c.catalogKey());
                idByKey.putIfAbsent(c.catalogKey(), m.getId());
            });
        }
        Map<Long, Ballot> suggested = effective(room, PhaseKind.SUGGEST);
        Map<Long, Ballot> vetoed = effective(room, PhaseKind.VETO);
        List<Recommender.Person> people = new ArrayList<>();
        for (Participant p : participants.findActiveByRoomId(room.getId())) {
            List<String> own = new ArrayList<>();
            Ballot s = suggested.get(p.getId());
            if (s != null) {
                for (Long id : payloads.read(s.getPayload(), Payloads.Suggest.class).menuIds()) {
                    if (keyById.containsKey(id)) own.add(keyById.get(id));
                }
            }
            List<String> dislikes = new ArrayList<>();
            List<String> vetoes = new ArrayList<>();
            Ballot v = vetoed.get(p.getId());
            if (v != null) {
                for (Payloads.VetoEntry e : payloads.read(v.getPayload(), Payloads.Veto.class).vetoes()) {
                    if (!keyById.containsKey(e.menuId())) continue;
                    (VetoReason.CANNOT_EAT.name().equals(e.reason()) ? vetoes : dislikes).add(keyById.get(e.menuId()));
                }
            }
            Map<String, List<String>> answers = new LinkedHashMap<>();
            Map<String, List<String>> strict = new LinkedHashMap<>();
            Ballot r = reasonBallots.get(p.getId());
            if (r != null) {
                for (Payloads.ReasonAnswer a : payloads.read(r.getPayload(), Payloads.ReasonAnswers.class).answers()) {
                    String key = keyById.get(a.menuId());
                    if (key == null) continue;
                    answers.put(key, a.reasons());
                    if (!a.strict().isEmpty()) strict.put(key, a.strict());
                }
            }
            people.add(new Recommender.Person(p.getId().toString(), own, dislikes, vetoes, answers, strict, Map.of(), true));
        }
        return Optional.of(new Room(engine.get(), people, keyById, idByKey, Recommender.proposalCounts(people)));
    }

    // ================================================================ 질문

    /** 내 질문 (최대 3개, 절대 제외 → 일반 불호 → 본인 제안). 선택지가 없는 메뉴는 이미 빠져 있다. */
    public List<RoomView.ReasonQuestion> questions(BattleRoom room, Participant me) {
        Optional<Room> r = room(room, Map.of());
        if (r.isEmpty()) return List.of();
        Recommender rec = r.get().engine().recommender();
        CatalogSnapshot snapshot = r.get().engine().snapshot();
        Recommender.Person person = r.get().person(me);
        Set<String> own = new HashSet<>(person.proposals());
        Set<String> d = new HashSet<>(person.dislikes());
        Set<String> v = new HashSet<>(person.vetoes());
        List<RoomView.ReasonQuestion> out = new ArrayList<>();
        for (String key : rec.questionPlan(own, d, v, r.get().counts())) {
            boolean positive = own.contains(key);
            String opinion = positive ? OPINION_PROPOSAL : v.contains(key) ? OPINION_EXCLUDE : OPINION_DISLIKE;
            List<RoomView.ReasonChoice> choices = new ArrayList<>();
            for (ReasonOption o : rec.options(key, positive)) choices.add(choice(snapshot, o, opinion));
            Long menuId = r.get().idByKey().get(key);
            RoomMenu menu = roomMenus.findById(menuId).orElseThrow();
            out.add(new RoomView.ReasonQuestion(menuId.toString(), menu.getName(), menu.getNameEn(), opinion, choices));
        }
        return out;
    }

    /** 문구: 기본은 이유 사전(또는 메뉴별 대체 문구), 절대 제외의 DIRECT는 직접 회피 문구, CHECK는 추가 체크를 붙인다. */
    private static RoomView.ReasonChoice choice(CatalogSnapshot snapshot, ReasonOption o, String opinion) {
        CatalogSnapshot.Reason reason = snapshot.reasons().get(o.reasonId());
        String ko = o.labelKoOverride() != null ? o.labelKoOverride() : reason.labelKo();
        String en = o.labelEnOverride() != null ? o.labelEnOverride() : reason.labelEn();
        boolean exclude = OPINION_EXCLUDE.equals(opinion);
        if (exclude && o.vetoEffect() == VetoEffect.DIRECT && o.vetoLabelKo() != null) {
            ko = o.vetoLabelKo();
            en = o.vetoLabelEn() != null ? o.vetoLabelEn() : en;
        }
        boolean check = exclude && o.vetoEffect() == VetoEffect.CHECK && o.strictEligible();
        return new RoomView.ReasonChoice(o.reasonId(), ko, en, check ? o.strictLabelKo() : null, check ? o.strictLabelEn() : null);
    }

    /** 질문을 받은 자리. 질문이 없는 사람은 이유 단계에서 기다리지 않는다. */
    public Set<Long> askedSeats(BattleRoom room) {
        Optional<Room> r = room(room, Map.of());
        if (r.isEmpty()) return Set.of();
        Recommender rec = r.get().engine().recommender();
        Set<Long> out = new HashSet<>();
        for (Recommender.Person p : r.get().people()) {
            if (!rec.questionPlan(new HashSet<>(p.proposals()), new HashSet<>(p.dislikes()), new HashSet<>(p.vetoes()),
                    r.get().counts()).isEmpty()) {
                out.add(Long.valueOf(p.id()));
            }
        }
        return out;
    }

    /** 배정된 메뉴·극성·선택지·추가 체크만 받는다. 이유는 표시 순서로, 메뉴는 ID 순으로 정규화한다. */
    public Payloads.ReasonAnswers validate(BattleRoom room, Participant me, BallotInput input) {
        Map<String, RoomView.ReasonQuestion> asked = new HashMap<>();
        for (RoomView.ReasonQuestion q : questions(room, me)) asked.put(q.menuId(), q);
        TreeMap<Long, Payloads.ReasonAnswer> out = new TreeMap<>();
        if (input.answers() != null) {
            for (BallotInput.ReasonChoice a : input.answers()) {
                RoomView.ReasonQuestion q = a == null ? null : asked.get(a.menuId());
                if (q == null) throw RoomAccess.invalid("answers", "질문받은 메뉴에만 이유를 고를 수 있어요.");
                List<String> reasons = a.reasons() == null ? List.of() : a.reasons();
                List<String> strict = a.strict() == null ? List.of() : a.strict();
                if (reasons.size() != new HashSet<>(reasons).size() || strict.size() != new HashSet<>(strict).size()
                        || !reasons.containsAll(strict)) {
                    throw RoomAccess.invalid("answers", "보기에서 한 번씩만 골라 주세요.");
                }
                List<String> ordered = new ArrayList<>();
                List<String> checks = new ArrayList<>();
                for (RoomView.ReasonChoice c : q.options()) {
                    if (reasons.contains(c.reasonId())) ordered.add(c.reasonId());
                    if (strict.contains(c.reasonId())) {
                        if (c.strictLabel() == null) throw RoomAccess.invalid("answers", "추가로 고를 수 없는 항목이에요.");
                        checks.add(c.reasonId());
                    }
                }
                if (ordered.size() != reasons.size()) throw RoomAccess.invalid("answers", "보기에 없는 이유예요.");
                Long id = Long.valueOf(q.menuId());
                if (out.containsKey(id)) throw RoomAccess.invalid("answers", "메뉴마다 한 번씩만 보내 주세요.");
                if (!ordered.isEmpty()) out.put(id, new Payloads.ReasonAnswer(id, ordered, checks));
            }
        }
        return new Payloads.ReasonAnswers(List.copyOf(out.values()));
    }

    // ================================================================ 추천

    /** 회차 키: 방마다 한 번만 추천하므로 방 ID로 고정한다. 새로고침·재계산에도 같은 순서가 나온다. */
    static String roomKey(BattleRoom room) {
        return "room-" + room.getId() + "-recommend-1";
    }

    public record Generated(List<Long> ids, Payloads.Recommendation recommendation) {}

    /** 승인 설정으로 추천을 계산하고, 카드 메뉴를 방 후보로 연결한다(없으면 카탈로그 값으로 새 행). */
    public Generated generate(BattleRoom room, Map<Long, Ballot> reasonBallots) {
        String key = roomKey(room);
        Optional<Room> r = room(room, reasonBallots);
        if (r.isEmpty()) return new Generated(List.of(), new Payloads.Recommendation(Recommender.STATUS_NONE, key, List.of()));
        Recommender.Result result;
        try {
            result = r.get().engine().recommender().recommend(r.get().people(), Recommender.Config.approved(key));
        } catch (IllegalArgumentException e) {
            log.warn("recommendation input rejected for room {}: {}", room.getId(), e.getMessage());
            return new Generated(List.of(), new Payloads.Recommendation(STATUS_ERROR, key, List.of()));
        }
        if (!Recommender.STATUS_CANDIDATES.equals(result.status())) {
            return new Generated(List.of(), new Payloads.Recommendation(result.status(), key, List.of()));
        }
        CatalogSnapshot snapshot = r.get().engine().snapshot();
        Map<String, Long> idByKey = new HashMap<>(r.get().idByKey());
        int position = roomMenus.maxPosition(room.getId());
        List<Long> ids = new ArrayList<>();
        List<Payloads.RecommendGroup> groups = new ArrayList<>();
        for (Recommender.Group g : result.groups()) {
            List<Payloads.RecommendCard> cards = new ArrayList<>();
            for (Recommender.Card c : g.menus()) {
                Long id = idByKey.get(c.menuKey());
                if (id == null) {
                    CatalogSnapshot.Menu m = snapshot.menuByCatalogKey(c.menuKey()).orElseThrow();
                    Long catalogMenuId = menus.findByCanonicalKey(m.canonicalKey()).map(Menu::getId).orElse(null);
                    id = roomMenus.saveAndFlush(RoomMenu.catalogPick(room.getId(), m.canonicalKey(), m.nameKo(), m.nameEn(),
                            m.legacyCategory(), catalogMenuId, ++position, m.familyKey())).getId();
                    idByKey.put(c.menuKey(), id);
                }
                ids.add(id);
                List<String> names = new ArrayList<>();
                List<String> namesEn = new ArrayList<>();
                for (String t : c.unconfirmedStrongTags()) {
                    names.add(snapshot.tags().get(t).nameKo());
                    namesEn.add(snapshot.tags().get(t).nameEn());
                }
                cards.add(new Payloads.RecommendCard(id, c.unconfirmedStrongTags(), names, namesEn));
            }
            String tagName;
            String tagNameEn;
            if (g.kind().equals("c")) {
                tagName = g.tag();
                tagNameEn = DisplayCategory.parse(g.tag()).labelEn();
            } else {
                tagName = snapshot.tags().get(g.tag()).nameKo();
                tagNameEn = snapshot.tags().get(g.tag()).nameEn();
            }
            groups.add(new Payloads.RecommendGroup(g.kind(), g.tag(), tagName, tagNameEn, g.title(), g.explanation(), cards));
        }
        return new Generated(ids, new Payloads.Recommendation(result.status(), key, groups));
    }

    /** 저장된 추천을 화면 모양으로. 문구·이름은 저장된 값만 쓴다. */
    public static RoomView.Recommendation view(Payloads.Recommendation rec) {
        if (rec == null || rec.groups().isEmpty()) return null;
        return new RoomView.Recommendation(rec.groups().stream().map(g -> new RoomView.RecommendGroup(g.kind(), g.tag(),
                g.tagName(), g.tagNameEn(), g.title(), g.explanation(),
                g.cards().stream().map(c -> new RoomView.RecommendCard(c.menuId().toString(), c.unconfirmedNames(),
                        c.unconfirmedNamesEn())).toList())).toList());
    }
}
