package com.todaymeokkit.service;

import com.todaymeokkit.catalog.CatalogSnapshot;
import com.todaymeokkit.catalog.CatalogSnapshot.EffectDirection;
import com.todaymeokkit.catalog.CatalogSnapshot.FeatureState;
import com.todaymeokkit.catalog.CatalogSnapshot.IndependentOption;
import com.todaymeokkit.catalog.CatalogSnapshot.Polarity;
import com.todaymeokkit.catalog.CatalogSnapshot.PriorityClass;
import com.todaymeokkit.catalog.CatalogSnapshot.ReasonOption;
import com.todaymeokkit.catalog.CatalogSnapshot.VetoEffect;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;

/**
 * 이유 기반 재추천 (명세 v1.1 §10.2~10.4). reference/integration_lab_v0.5/recommend.py를 그대로 옮겼다.
 * 서버·DB와 무관한 순수 계산이며, 메뉴는 참조 구현과 같은 catalog_key(menu_key)로 다룬다.
 * 동점 순서의 SHA-256도 catalog_key로 계산해야 참조 결과와 같아진다.
 * 정책을 바꾸지 말 것: 결과는 RecommenderGoldenTest가 참조 구현 출력과 비교한다.
 */
public final class Recommender {

    /** recommend.py Config. 승인 설정은 {@link #approved(String)}, 기본값은 비교 실험용. */
    public record Config(int positive, int dislike, int strong, int category, int cap, boolean guarded,
                         boolean evidenceFirst, boolean coverage, boolean ordinaryBalance, boolean searchOnly,
                         boolean familySearchException, String tieSeed) {
        public static Config basic() {
            return new Config(2, 3, 6, 1, 2, true, true, true, true, false, false, "");
        }

        /** 저장된 방·회차 키를 쓴다. 새로고침마다 새 키를 만들지 않는다. */
        public static Config approved(String roomKey) {
            if (roomKey == null || roomKey.isBlank()) throw new IllegalArgumentException("stable room/round key required");
            return new Config(2, 3, 6, 1, 2, true, true, true, true, false, true, roomKey);
        }

        public Config withSearchOnly(boolean value) {
            return new Config(positive, dislike, strong, category, cap, guarded, evidenceFirst, coverage,
                    ordinaryBalance, value, familySearchException, tieSeed);
        }
    }

    /** 참가자 한 명의 최초 의견과 이유 응답. 키는 catalog_key, 값은 reason_id / option_id. */
    public record Person(String id, List<String> proposals, List<String> dislikes, List<String> vetoes,
                         Map<String, List<String>> answers, Map<String, List<String>> strictAnswers,
                         Map<String, List<String>> independentAnswers, boolean opinionSubmitted) {
        public Person {
            proposals = List.copyOf(proposals);
            dislikes = List.copyOf(dislikes);
            vetoes = List.copyOf(vetoes);
            answers = copy(answers);
            strictAnswers = copy(strictAnswers);
            independentAnswers = copy(independentAnswers);
        }

        private static Map<String, List<String>> copy(Map<String, List<String>> map) {
            Map<String, List<String>> out = new LinkedHashMap<>();
            if (map != null) map.forEach((k, v) -> out.put(k, List.copyOf(v)));
            return Collections.unmodifiableMap(out);
        }
    }

    public record Card(String menuKey, String name, int score, int strongPeople, int unknownPeople, int positivePeople,
                       boolean familyException, List<String> unconfirmedStrongTags, boolean requiresConfirmation,
                       String confirmationLabel) {}

    public record Group(String kind, String tag, List<String> people, int priority, String title, String explanation,
                        List<Card> menus) {}

    public record Rejected(String kind, String tag, String reason) {}

    public record PersonDetail(String id, int P, int D, int V, int C, List<String> p, List<String> d, List<String> v,
                               List<String> unknown, int score) {}

    public record Audit(String menuKey, String name, String family, String category, int score, int strongPeople,
                        int unknownPeople, int positivePeople, List<PersonDetail> details, List<String> excluded,
                        boolean familyException) {}

    public record Result(List<String> original, List<Group> groups, List<Rejected> unselectedReasons, int eligibleCount,
                         Map<String, Audit> candidateAudit, String notice, List<String> unconfirmedStrongTags,
                         String status) {
        public List<String> cardKeys() {
            return groups.stream().flatMap(g -> g.menus().stream()).map(Card::menuKey).toList();
        }
    }

    public static final String STATUS_MEDICAL = "MEDICAL_CONFIRMATION_REQUIRED";
    public static final String STATUS_CANDIDATES = "CANDIDATES";
    public static final String STATUS_NONE = "NO_CANDIDATES";
    public static final String NOTICE = "일반적인 조리 특성 기반 후보입니다. 실제 재료와 조리법은 다를 수 있으며 섭취 안전을 보장하지 않습니다.";

    private static final String POS = "positive";
    private static final String NEG = "negative";
    private static final Map<String, Integer> STRENGTH = Map.of("v", 3, "p", 2, "d", 2, "c", 1);

    // ================================================================ recommend.py Catalog

    private final CatalogSnapshot snapshot;
    private final Map<String, CatalogSnapshot.Menu> menus = new LinkedHashMap<>();
    private final Map<String, ReasonOption> optionRows = new HashMap<>();
    private final Set<String> questionable = new HashSet<>();
    private final Set<String> mealTags = new HashSet<>();
    private final Map<String, IndependentOption> independent = new HashMap<>();
    private final Set<String> strictOptions = new HashSet<>();
    private final Set<String> related = new HashSet<>();

    /**
     * @param includeUnverifiedIndependent 안전 확인이 안 된 독립 체크(갑각류 알레르기)도 질문 대상으로 볼지.
     *     참조 실험과 비교할 때만 true. 서비스는 false: 안전 확인 절차 검증 전에는 배포하지 않는다 (§10.2).
     */
    public Recommender(CatalogSnapshot snapshot, boolean includeUnverifiedIndependent) {
        this.snapshot = snapshot;
        for (CatalogSnapshot.Menu m : snapshot.menus()) menus.put(m.catalogKey(), m);
        Set<String> mealReasons = new HashSet<>();
        for (ReasonOption o : snapshot.rows().reasonOptions()) {
            String m = catalogKey(o.canonicalKey());
            String pol = polarity(o.polarity());
            optionRows.put(m + "|" + pol + "|" + o.reasonId(), o);
            questionable.add(m + "|" + pol);
            if (o.priorityClass() == PriorityClass.MEAL_DESIRE) mealReasons.add(o.reasonId());
            if (o.strictEligible()) strictOptions.add(m + "|" + o.reasonId());
        }
        for (CatalogSnapshot.Reason r : snapshot.reasons().values()) {
            if (mealReasons.contains(r.reasonId()) && r.tagId() != null) mealTags.add(r.tagId());
        }
        for (IndependentOption o : snapshot.rows().independentOptions()) {
            if (!includeUnverifiedIndependent && !o.safetyVerified()) continue;
            String m = catalogKey(o.canonicalKey());
            independent.put(m + "|" + o.optionId(), o);
            questionable.add(m + "|" + NEG);
        }
        mealTags.add("light");
        mealTags.add("hearty");
        for (CatalogSnapshot.TagRelation r : snapshot.relations()) related.add(pair(r.fromTag(), r.toTag()));
    }

    private String catalogKey(String canonicalKey) {
        return snapshot.menu(canonicalKey).orElseThrow().catalogKey();
    }

    private static String polarity(Polarity p) {
        return p == Polarity.POSITIVE ? POS : NEG;
    }

    private static String pair(String a, String b) {
        return a.compareTo(b) <= 0 ? a + "|" + b : b + "|" + a;
    }

    private CatalogSnapshot.Menu menu(String key) {
        CatalogSnapshot.Menu m = menus.get(key);
        if (m == null) throw new IllegalArgumentException("unknown menu");
        return m;
    }

    private Set<String> parents(String tag) {
        return snapshot.ancestors(tag);
    }

    private FeatureState state(String m, String t) {
        return snapshot.state(menu(m).canonicalKey(), t);
    }

    public boolean present(String m, String t) {
        if (t.equals("spicy")) return snapshot.policy(menu(m).canonicalKey()).orElseThrow().spicyOperational();
        FeatureState s = state(m, t);
        return s == FeatureState.TYPICAL_PRESENT || s == FeatureState.DERIVED_PRESENT;
    }

    public boolean absent(String m, String t) {
        return !present(m, t) && state(m, t) == FeatureState.TYPICAL_ABSENT;
    }

    /** 한 사람의 일치 집합에서 상위·하위가 같이 있으면 구체적인 하위만 센다. */
    private Set<String> compact(Set<String> tags) {
        Set<String> out = new HashSet<>(tags);
        for (String t : tags) {
            for (String p : parents(t)) if (tags.contains(p)) out.remove(p);
        }
        return out;
    }

    private int count(Set<String> tags, int cap, boolean guarded) {
        Set<String> c = compact(tags);
        // 향 중복만 합친다. 튀김/기름짐 등 독립 특징은 따로 센다.
        if (guarded && c.contains("strong") && c.contains("spice")) c.remove("strong");
        return Math.min(cap, c.size());
    }

    // ================================================================ question_plan

    /** 참가자당 최대 3개: 절대 제외 → 일반 불호 → 본인 제안, 같은 순위는 제안 수 내림차순·catalog_key 순. */
    public List<String> questionPlan(Set<String> own, Set<String> d, Set<String> v, Map<String, Integer> counts) {
        Comparator<String> order = Comparator.<String>comparingInt(m -> -counts.getOrDefault(m, 0))
                .thenComparing(Comparator.naturalOrder());
        List<String> ranked = new ArrayList<>();
        for (Set<String> s : List.of(v, d, own)) ranked.addAll(s.stream().sorted(order).toList());
        List<String> out = new ArrayList<>();
        for (String m : ranked) {
            if (questionable.contains(m + "|" + (own.contains(m) ? POS : NEG))) out.add(m);
            if (out.size() == 3) break;
        }
        return out;
    }

    public static Map<String, Integer> proposalCounts(List<Person> people) {
        Map<String, Integer> counts = new HashMap<>();
        for (Person p : people) for (String m : p.proposals()) counts.merge(m, 1, Integer::sum);
        return counts;
    }

    /** 질문 화면에 보일 이유 선택지 (표시 순서대로). */
    public List<ReasonOption> options(String menuKey, boolean positive) {
        return snapshot.reasonOptions(menu(menuKey).canonicalKey(), positive ? Polarity.POSITIVE : Polarity.NEGATIVE);
    }

    public List<IndependentOption> independentOptions(String menuKey) {
        return independent.entrySet().stream().filter(e -> e.getKey().startsWith(menuKey + "|"))
                .map(Map.Entry::getValue).toList();
    }

    // ================================================================ collect

    private static final class Signal {
        final String id;
        final Set<String> p = new HashSet<>(), d = new HashSet<>(), v = new HashSet<>(), c = new HashSet<>();
        final Set<String> recent = new HashSet<>(), medical = new HashSet<>();

        Signal(String id) { this.id = id; }

        Set<String> of(String kind) {
            return switch (kind) {
                case "v" -> v;
                case "p" -> p;
                case "d" -> d;
                default -> c;
            };
        }
    }

    private record Negative(boolean veto, List<String> reasons) {}

    private record Collected(Set<String> original, Map<String, List<Negative>> negative, List<Signal> signals) {}

    private static IllegalArgumentException invalid(String message) {
        return new IllegalArgumentException(message);
    }

    /** decision.tally의 투표 계약 검사 (최초 판정과 같은 규칙). */
    private void validateVotes(List<Person> people) {
        Set<String> ids = new HashSet<>();
        for (Person p : people) ids.add(p.id());
        if (people.size() < 2 || people.size() > 12 || ids.size() != people.size()) {
            throw invalid("invalid participant count/ID");
        }
        Set<String> original = new HashSet<>();
        for (Person p : people) original.addAll(p.proposals());
        for (String m : original) {
            CatalogSnapshot.Menu row = menus.get(m);
            if (row == null || !row.active()) throw invalid("unknown menu");
        }
        for (Person p : people) {
            for (List<String> list : List.of(p.proposals(), p.dislikes(), p.vetoes())) {
                if (list.size() != new HashSet<>(list).size()) throw invalid("duplicate menu");
            }
            Set<String> own = new HashSet<>(p.proposals());
            Set<String> d = new HashSet<>(p.dislikes());
            Set<String> x = new HashSet<>(p.vetoes());
            Set<String> dx = new HashSet<>(d);
            dx.addAll(x);
            if (own.size() > 3 || !Collections.disjoint(own, dx) || !Collections.disjoint(d, x) || !original.containsAll(dx)) {
                throw invalid("invalid opinion");
            }
            if (!p.opinionSubmitted() && !dx.isEmpty()) throw invalid("unsubmitted opinion");
        }
    }

    private Collected collect(List<Person> people) {
        validateVotes(people);
        Set<String> original = new HashSet<>();
        for (Person p : people) original.addAll(p.proposals());
        Map<String, Integer> counts = proposalCounts(people);
        List<Signal> signals = new ArrayList<>();
        Map<String, List<Negative>> negative = new HashMap<>();
        for (Person p : people) {
            Set<String> own = new HashSet<>(p.proposals());
            Set<String> d = new HashSet<>(p.dislikes());
            Set<String> v = new HashSet<>(p.vetoes());
            List<String> questions = questionPlan(own, d, v, counts);
            Map<String, List<String>> answers = p.answers();
            Map<String, List<String>> ind = p.independentAnswers();
            Map<String, List<String>> strict = p.strictAnswers();
            Set<String> asked = new HashSet<>(answers.keySet());
            asked.addAll(ind.keySet());
            if (!questions.containsAll(asked)) throw invalid("unassigned question");
            if (!v.containsAll(strict.keySet()) || !answers.keySet().containsAll(strict.keySet())) {
                throw invalid("invalid strict source");
            }
            Signal s = new Signal(p.id());
            for (String m : own) s.c.add(menu(m).displayCategory().labelKo());
            for (Map.Entry<String, List<String>> e : strict.entrySet()) {
                String m = e.getKey();
                List<String> rs = e.getValue();
                if (rs.size() != new HashSet<>(rs).size() || !answers.get(m).containsAll(rs)
                        || !rs.stream().allMatch(r -> strictOptions.contains(m + "|" + r))) {
                    throw invalid("invalid extra checkbox");
                }
            }
            for (Map.Entry<String, List<String>> e : ind.entrySet()) {
                String m = e.getKey();
                List<String> rs = e.getValue();
                if (!(d.contains(m) || v.contains(m)) || rs.size() != new HashSet<>(rs).size()
                        || !rs.stream().allMatch(r -> independent.containsKey(m + "|" + r))) {
                    throw invalid("invalid independent option");
                }
                for (String r : rs) s.medical.add(independent.get(m + "|" + r).effectTagId());
            }
            Set<String> dv = new HashSet<>(d);
            dv.addAll(v);
            for (String m : dv) {
                negative.computeIfAbsent(m, k -> new ArrayList<>()).add(new Negative(v.contains(m), answers.getOrDefault(m, List.of())));
            }
            for (Map.Entry<String, List<String>> e : answers.entrySet()) {
                String m = e.getKey();
                List<String> rs = e.getValue();
                String pol = own.contains(m) ? POS : NEG;
                if (rs.size() != new HashSet<>(rs).size()) throw invalid("duplicate reason");
                for (String r : rs) {
                    ReasonOption opt = optionRows.get(m + "|" + pol + "|" + r);
                    if (opt == null) throw invalid("unavailable reason");
                    EffectDirection direction = opt.effectDirection();
                    String tag = opt.effectTagId();
                    if (direction == EffectDirection.RECENT_FAMILY) {
                        s.recent.add(menu(m).familyKey());
                        continue;
                    }
                    if (v.contains(m) && (opt.vetoEffect() == VetoEffect.DIRECT || strict.getOrDefault(m, List.of()).contains(r))) {
                        s.v.add(opt.strictTargetTag());
                    } else if (direction == EffectDirection.PREFER) {
                        s.p.add(tag);
                    } else if (direction == EffectDirection.AVOID) {
                        s.d.add(tag);
                    } else {
                        throw invalid("unknown effect");
                    }
                }
            }
            s.d.removeAll(s.v);
            s.d.removeIf(t -> !Collections.disjoint(parents(t), s.v));
            signals.add(s);
        }
        return new Collected(original, negative, signals);
    }

    // ================================================================ recommend

    private static final class Candidate {
        final String menuKey, name, family, category;
        final int score, strongPeople, unknownPeople, positivePeople;
        final List<PersonDetail> details;
        final List<String> excluded;
        final boolean familyException;

        Candidate(String menuKey, String name, String family, String category, int score, int strongPeople,
                  int unknownPeople, int positivePeople, List<PersonDetail> details, List<String> excluded,
                  boolean familyException) {
            this.menuKey = menuKey;
            this.name = name;
            this.family = family;
            this.category = category;
            this.score = score;
            this.strongPeople = strongPeople;
            this.unknownPeople = unknownPeople;
            this.positivePeople = positivePeople;
            this.details = details;
            this.excluded = excluded;
            this.familyException = familyException;
        }

        Audit audit() {
            return new Audit(menuKey, name, family, category, score, strongPeople, unknownPeople, positivePeople,
                    details, List.copyOf(excluded), familyException);
        }
    }

    private static final class GroupDraft {
        final String kind, tag;
        final List<String> people;
        final int priority;
        final List<Candidate> pool;

        GroupDraft(String kind, String tag, List<String> people, int priority, List<Candidate> pool) {
            this.kind = kind;
            this.tag = tag;
            this.people = people;
            this.priority = priority;
            this.pool = pool;
        }
    }

    private record Chosen(Group group, Set<String> pool) {}

    private static List<String> sorted(Collection<String> values) {
        return new ArrayList<>(new TreeSet<>(values));
    }

    private static Set<String> presentIn(Recommender c, String m, Set<String> tags) {
        Set<String> out = new HashSet<>();
        for (String t : tags) if (c.present(m, t)) out.add(t);
        return out;
    }

    public Result recommend(List<Person> people, Config config) {
        Collected collected = collect(people);
        Set<String> original = collected.original();
        List<Signal> signals = collected.signals();
        Map<String, Set<String>> origFams = new HashMap<>();
        for (String m : original) origFams.computeIfAbsent(menu(m).familyKey(), k -> new HashSet<>()).add(m);
        boolean anyMedical = signals.stream().anyMatch(s -> !s.medical.isEmpty());

        Map<String, Candidate> audit = new LinkedHashMap<>();
        List<Candidate> eligible = new ArrayList<>();
        for (CatalogSnapshot.Menu row : menus.values()) {
            String m = row.catalogKey();
            List<String> why = new ArrayList<>();
            String fam = row.familyKey();
            boolean exception = false;
            if (!row.active()) why.add("inactive");
            if (!config.searchOnly() && !row.gridEligible()) why.add("search_only");
            if (signals.stream().anyMatch(s -> s.recent.contains(fam))) why.add("recent_family");
            if (anyMedical) why.add(present(m, "crustacean") ? "medical_known_conflict" : "medical_safety_unverified");
            if (original.contains(m)) {
                why.add("original_id");
            } else if (origFams.containsKey(fam)) {
                // 보수적 예외: 계열 안 모든 최초 메뉴에 부정 의견이 있고, 응답마다 구체적 이유만 있으며,
                // 후보가 그 이유 전부를 명시적 특징 근거로 해결할 때만. 미확인에서 추정하지 않고 "오늘은" 예외도 없다.
                List<String[]> evidence = new ArrayList<>();
                boolean allowed = true;
                for (String old : origFams.get(fam)) {
                    List<Negative> neg = collected.negative().getOrDefault(old, List.of());
                    if (neg.isEmpty()) allowed = false;
                    for (Negative n : neg) {
                        if (n.reasons().isEmpty()) allowed = false;
                        for (String r : n.reasons()) {
                            ReasonOption o = optionRows.get(old + "|" + NEG + "|" + r);
                            EffectDirection direction = o.effectDirection();
                            if (direction != EffectDirection.PREFER && direction != EffectDirection.AVOID) {
                                allowed = false;
                                continue;
                            }
                            evidence.add(new String[] {direction.name(), o.effectTagId()});
                        }
                    }
                }
                exception = !evidence.isEmpty() && allowed && evidence.stream().allMatch(e ->
                        e[0].equals("PREFER") ? present(m, e[1]) : absent(m, e[1]));
                if (!exception) why.add("original_family");
                else if (config.familySearchException()) why.remove("search_only");
            }
            // 강한 조건(hard) 입력은 collect에서 거절하므로 여기까지 오지 않는다 (참조 구현과 같음).

            List<PersonDetail> details = new ArrayList<>();
            for (Signal s : signals) {
                Set<String> p = presentIn(this, m, s.p);
                Set<String> v = presentIn(this, m, s.v);
                Set<String> d = presentIn(this, m, s.d);
                // 같은 상위·하위 일치를 두 강도로 두 번 깎지 않는다
                d.removeIf(t -> v.stream().anyMatch(z -> parents(z).contains(t)));
                int pu = count(p, config.cap(), config.guarded());
                int du = count(d, config.cap(), config.guarded());
                int vu = count(v, config.cap(), config.guarded());
                Set<String> unknown = new HashSet<>();
                for (String t : s.v) if (!t.equals("spicy") && !present(m, t) && !absent(m, t)) unknown.add(t);
                int cat = s.c.contains(row.displayCategory().labelKo()) ? 1 : 0;
                details.add(new PersonDetail(s.id, pu, du, vu, cat, sorted(p), sorted(d), sorted(v), sorted(unknown),
                        config.positive() * pu - config.dislike() * du - config.strong() * vu + config.category() * cat));
            }
            int score = 0, strongPeople = 0, unknownPeople = 0, positivePeople = 0;
            for (PersonDetail x : details) {
                score += x.score();
                if (x.V() > 0) strongPeople++;
                if (!x.unknown().isEmpty()) unknownPeople++;
                if (x.P() > 0) positivePeople++;
            }
            if (config.guarded() && strongPeople > 0) why.add("known_strong_conflict");
            Candidate a = new Candidate(m, row.nameKo(), fam, row.displayCategory().labelKo(), score, strongPeople,
                    unknownPeople, positivePeople, List.copyOf(details), why, exception);
            audit.put(m, a);
            if (why.isEmpty()) eligible.add(a);
        }

        // 모든 강한 회피 태그의 부재 근거가 있는 계열이 3개 이상이면, 9개를 채우려고 미확인 후보를 넣지 않는다.
        Set<String> knownFamilies = new HashSet<>();
        for (Candidate a : eligible) if (a.unknownPeople == 0) knownFamilies.add(a.family);
        boolean anyStrong = signals.stream().anyMatch(s -> !s.v.isEmpty());
        if (config.evidenceFirst() && anyStrong && knownFamilies.size() >= 3) {
            for (Candidate a : eligible) {
                if (a.unknownPeople > 0) a.excluded.add("strong_unknown_sufficient_documented_alternatives");
            }
            eligible = eligible.stream().filter(a -> a.excluded.isEmpty()).toList();
        }

        // 실제 응답 신호에서 그룹을 만든다. 부정 이유는 명시적 부재 근거가 있어야 한다.
        List<GroupDraft> groups = new ArrayList<>();
        for (String kind : List.of("v", "p", "d", "c")) {
            Map<String, Set<String>> votes = new LinkedHashMap<>();
            for (Signal s : signals) {
                for (String t : sorted(s.of(kind))) votes.computeIfAbsent(t, k -> new HashSet<>()).add(s.id);
            }
            for (Map.Entry<String, Set<String>> e : votes.entrySet()) {
                String t = e.getKey();
                List<Candidate> matches = new ArrayList<>();
                for (Candidate a : eligible) {
                    boolean match = switch (kind) {
                        case "c" -> a.category.equals(t);
                        case "p" -> present(a.menuKey, t);
                        default -> absent(a.menuKey, t);
                    };
                    if (match) matches.add(a);
                }
                int weight = kind.equals("p") && mealTags.contains(t) ? 3 : STRENGTH.get(kind);
                groups.add(new GroupDraft(kind, t, sorted(e.getValue()), e.getValue().size() * weight, matches));
            }
        }
        // 근거 있는 후보가 있으면 강한 회피가 먼저 기회를 얻는다. 근거 없는 부재 그룹은 만들지 않는다.
        groups.sort(Comparator.<GroupDraft>comparingInt(g -> g.kind.equals("v") && config.guarded() ? -1 : 0)
                .thenComparingInt(g -> -g.priority)
                .thenComparingInt(g -> -STRENGTH.get(g.kind))
                .thenComparing(g -> g.tag));

        Set<String> used = new HashSet<>();
        List<Chosen> selected = new ArrayList<>();
        List<Rejected> rejected = new ArrayList<>();
        Set<String> covered = new HashSet<>();
        while (!groups.isEmpty()) {
            if (config.coverage() && !selected.isEmpty()) {
                // 강한 이유는 우선순위를 유지한다. 나머지는 아직 대표되지 않은 사람을 먼저, 그다음 원래 근거 우선순위.
                // 보인 카드 중 어떤 것도 일반 회피를 해결하지 않으면 근거 있는 대안 그룹에 기회를 준다(거부권 아님).
                groups.sort(Comparator.<GroupDraft>comparingInt(g -> g.kind.equals("v") && config.guarded() ? -1 : 0)
                        .thenComparingInt(g -> unmetOrdinary(g, selected, config) ? -1 : 0)
                        .thenComparingInt(g -> -newPeople(g, covered))
                        .thenComparingInt(g -> -g.priority)
                        .thenComparingInt(g -> -STRENGTH.get(g.kind))
                        .thenComparing(g -> g.tag));
            }
            GroupDraft g = groups.remove(0);
            String kind = g.kind, t = g.tag;
            List<Candidate> pool = g.pool;
            Set<String> keys = new HashSet<>();
            for (Candidate a : pool) keys.add(a.menuKey);
            if (pool.isEmpty()) {
                rejected.add(new Rejected(kind, t, "no_grounded_candidates"));
                continue;
            }
            if (selected.size() >= 3) {
                rejected.add(new Rejected(kind, t, "group_limit"));
                continue;
            }
            if (config.guarded() && selected.stream().anyMatch(old -> redundant(g, keys, old))) {
                rejected.add(new Rejected(kind, t, "redundant_signal"));
                continue;
            }
            List<Candidate> ranked = new ArrayList<>(pool);
            ranked.sort(Comparator.<Candidate>comparingInt(a -> config.guarded() ? a.unknownPeople : 0)
                    .thenComparingInt(a -> -a.score)
                    .thenComparingInt(a -> -a.positivePeople)
                    .thenComparing(a -> config.tieSeed().isEmpty() ? a.name : sha256(config.tieSeed() + "|" + a.menuKey))
                    .thenComparing(a -> a.menuKey));
            List<Card> chosen = new ArrayList<>();
            for (Candidate a : ranked) {
                if (used.contains(a.family)) continue;
                used.add(a.family);
                Set<String> unconfirmed = new TreeSet<>();
                for (PersonDetail d : a.details) unconfirmed.addAll(d.unknown());
                chosen.add(new Card(a.menuKey, a.name, a.score, a.strongPeople, a.unknownPeople, a.positivePeople,
                        a.familyException, List.copyOf(unconfirmed), a.unknownPeople > 0,
                        a.unknownPeople > 0 ? "피하고 싶은 특징 확인 필요" : ""));
                if (chosen.size() == 3) break;
            }
            if (chosen.isEmpty()) {
                rejected.add(new Rejected(kind, t, "families_already_used"));
                continue;
            }
            String[] text = text(kind, t);
            covered.addAll(g.people);
            selected.add(new Chosen(new Group(kind, t, g.people, g.priority, text[0], text[1], List.copyOf(chosen)), keys));
        }

        List<Group> out = selected.stream().map(Chosen::group).toList();
        Set<String> unconfirmed = new TreeSet<>();
        for (Group g : out) for (Card x : g.menus()) for (PersonDetail d : audit.get(x.menuKey()).details) unconfirmed.addAll(d.unknown());
        Map<String, Audit> audits = new LinkedHashMap<>();
        audit.forEach((k, a) -> audits.put(k, a.audit()));
        String status = anyMedical ? STATUS_MEDICAL : out.isEmpty() ? STATUS_NONE : STATUS_CANDIDATES;
        return new Result(sorted(original), out, List.copyOf(rejected), eligible.size(), Collections.unmodifiableMap(audits),
                NOTICE, List.copyOf(unconfirmed), status);
    }

    private boolean unmetOrdinary(GroupDraft g, List<Chosen> selected, Config config) {
        if (!config.ordinaryBalance() || !g.kind.equals("d") || g.pool.isEmpty()) return false;
        for (Chosen prev : selected) for (Card x : prev.group().menus()) if (absent(x.menuKey(), g.tag)) return false;
        return true;
    }

    private static int newPeople(GroupDraft g, Set<String> covered) {
        int n = 0;
        for (String p : new HashSet<>(g.people)) if (!covered.contains(p)) n++;
        return n;
    }

    private boolean redundant(GroupDraft g, Set<String> keys, Chosen old) {
        if (!g.kind.equals(old.group().kind())) return false;
        Set<String> both = new HashSet<>(keys);
        both.retainAll(old.pool());
        Set<String> either = new HashSet<>(keys);
        either.addAll(old.pool());
        boolean overlap = related.contains(pair(g.tag, old.group().tag())) || (double) both.size() / either.size() >= .8;
        return overlap && new HashSet<>(g.people).equals(new HashSet<>(old.group().people()));
    }

    private String[] text(String kind, String t) {
        String label = kind.equals("c") ? t : snapshot.tags().get(t).nameKo();
        String title = switch (kind) {
            case "c" -> label + " 메뉴";
            case "p" -> label + " 선호를 반영한 메뉴";
            default -> label + " 회피를 반영한 메뉴";
        };
        boolean avoid = kind.equals("d") || kind.equals("v");
        if (t.equals("spicy") && avoid) title = "대표 매운 메뉴를 제외한 대안";
        if (t.equals("soup") && kind.equals("p")) title = "국물 요리";
        if (t.equals("spice") && avoid) title = "향신료 향을 피한 메뉴";
        String explanation = switch (kind) {
            case "c" -> "처음 제안된 음식과 다른 같은 카테고리의 메뉴예요.";
            case "p" -> "일반적인 음식 특징 데이터에서 해당 특징이 확인된 메뉴예요.";
            default -> "일반적인 조리 형태에서 해당 특징이 없다고 기록된 메뉴예요.";
        };
        if (avoid) {
            switch (t) {
                case "odor_transfer" -> {
                    title = "직접 구이 연기 부담이 적은 메뉴";
                    explanation = "보통 완성된 요리로 제공되는 후보예요. 식당의 환기나 옷에 남는 냄새는 보장할 수 없어요.";
                }
                case "self_cooking" -> {
                    title = "직접 조리하지 않아도 되는 메뉴";
                    explanation = "보통 완성된 상태로 제공되는 후보예요. 식당별 제공 방식은 다를 수 있어요.";
                }
                case "creamy" -> {
                    title = "크림소스가 중심이 아닌 메뉴";
                    explanation = "일반적인 조리 형태 기준이에요. 실제 소스나 재료는 다를 수 있어요.";
                }
                case "eating_effort" -> {
                    title = "뼈나 껍질을 발라 먹는 부담이 적은 메뉴";
                    explanation = "일반적인 손질 및 제공 형태 기준이에요. 개인차와 조리법 차이가 있어요.";
                }
                case "spicy" -> explanation = "대표 매운 메뉴 목록에서 제외되고 일반적인 비매운 특성이 기록된 후보예요. 실제 맵기는 확인이 필요해요.";
                default -> { }
            }
        }
        return new String[] {title, explanation};
    }

    private static String sha256(String text) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
