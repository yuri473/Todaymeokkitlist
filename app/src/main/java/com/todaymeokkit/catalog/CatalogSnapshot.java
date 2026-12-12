package com.todaymeokkit.catalog;

import com.todaymeokkit.domain.MenuCategory;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 음식 카탈로그 v0.3.1 + 특징·이유 데이터(integration_lab v0.5)의 불변 메모리 사본 (docs/CONTRACT.md §3).
 * TSV에서 읽든(TsvCatalogQuery) DB에서 읽든 같은 모양이 되어야 한다. 행 순서는 원본 순서를 유지한다.
 * 메뉴는 canonical_key, 계열은 family_key, 특징은 tag_id, 이유는 reason_id로 찾는다.
 * 생성할 때 참조 무결성을 검사하고, 어긋나면 IllegalStateException을 던진다.
 */
public final class CatalogSnapshot {

    // ------------------------------------------------------------------ 값 종류 (TSV 값과 같은 이름)

    public enum FeatureState { TYPICAL_PRESENT, DERIVED_PRESENT, TYPICAL_ABSENT, UNKNOWN }
    public enum Polarity { POSITIVE, NEGATIVE }
    public enum EffectDirection { PREFER, AVOID, RECENT_FAMILY }
    public enum EffectScope { FEATURE, ROOM_FAMILY }
    public enum VetoEffect { NONE, DIRECT, CHECK }
    public enum PriorityClass { NORMAL, MEAL_DESIRE }
    public enum TagRelationType { IS_A, RELATED, OPPOSITE_AXIS }
    public enum Opinion { GENERAL_DISLIKE, ABSOLUTE_EXCLUDE }

    // ------------------------------------------------------------------ 행 (TSV 한 줄 = 레코드 하나)

    /**
     * menu_catalog.tsv 한 줄. canonicalKey는 기존 메뉴면 existing_canonical_key, 신규면 이름의 정규화 키.
     * legacyDbId는 카탈로그 작성 당시 DB id(매핑 검증용 기록)일 뿐이며 연결에 쓰지 않는다.
     */
    public record Menu(String canonicalKey, String catalogKey, String familyKey, String nameKo, String nameEn,
                       DisplayCategory displayCategory, MenuCategory legacyCategory, String originalCategory,
                       boolean active, boolean gridEligible, boolean searchEligible,
                       boolean expandEligible, Integer expandOrder, int variantWeight, String exposureGroup,
                       String mappingStatus, Long legacyDbId, String sourceRef,
                       String imageStatus, String imageNote, String featureStatus) {}

    /** menu_families.tsv 한 줄. fixed = 매 방 고정 노출 계열(대분류마다 3개). */
    public record Family(String familyKey, String nameKo, DisplayCategory displayCategory, String selectionType,
                         boolean fixed, String exposureGroup, boolean gridAvailable, boolean expandEnabled) {}

    /** menu_alias_suggestions.tsv 한 줄. status: SUGGESTED / EXISTING_ALIAS. */
    public record Alias(String alias, String canonicalKey, String status) {}

    /** feature_dictionary.tsv 한 줄. */
    public record FeatureTag(String tagId, String category, String nameKo, String nameEn, String kind,
                             String reviewStatus, boolean strictAvoidanceEnabled,
                             String strictLabelKo, String strictLabelEn) {}

    /** menu_features.tsv 한 줄. 메뉴 × 특징 전체 행렬이다. */
    public record MenuFeature(String canonicalKey, String tagId, FeatureState state, String basis,
                              String reviewStatus) {}

    /** tag_relations.tsv 한 줄. */
    public record TagRelation(String fromTag, String toTag, TagRelationType relation, String rule) {}

    /** reason_dictionary.tsv 한 줄. tagId·effectTagId는 RECENT_FAMILY 이유에서 null. */
    public record Reason(String reasonId, String tagId, Polarity polarity, String labelKo, String labelEn,
                         boolean generalize, String reviewStatus, String effectTagId,
                         EffectDirection effectDirection, EffectScope effectScope) {}

    /** menu_reason_options.tsv 한 줄: 이 메뉴에서 물어볼 수 있는 이유와 표시 순서·조건. 빈 문자열은 null. */
    public record ReasonOption(String canonicalKey, Polarity polarity, int displayOrder, String reasonId,
                               String reviewStatus, String labelKoOverride, String labelEnOverride,
                               boolean strictEligible, VetoEffect vetoEffect, String vetoLabelKo, String vetoLabelEn,
                               String strictLabelKo, String strictLabelEn, String strictTargetTag,
                               PriorityClass priorityClass, String effectTagId,
                               EffectDirection effectDirection, EffectScope effectScope) {}

    /** menu_independent_options.tsv 한 줄 (갑각류 알레르기 등). safetyVerified=false면 배포 금지. */
    public record IndependentOption(String canonicalKey, String optionId, String labelKo, String labelEn,
                                    Set<Opinion> allowedOpinions, String requiresReasonId, String effectTagId,
                                    String effectDirection, String scope, boolean defaultChecked,
                                    boolean safetyVerified) {}

    /** menu_feature_policy.tsv 한 줄. */
    public record FeaturePolicy(String canonicalKey, boolean spicyOperational, boolean crustaceanPromptEligible,
                                boolean crustaceanRecipeVariable, boolean eatingEffortPromptCandidate,
                                boolean allergySafetyVerified, boolean odorTransferPromptCandidate,
                                boolean selfCookingPromptCandidate) {}

    /** expand_candidates.tsv 한 줄: 펼치기 화면의 순서. */
    public record ExpandCandidate(String familyKey, String canonicalKey, int displayOrder) {}

    // ------------------------------------------------------------------ 원본 행 묶음

    public record Rows(String version, List<Menu> menus, List<Family> families, List<Alias> aliases,
                       List<ExpandCandidate> expandCandidates, List<FeatureTag> tags, List<MenuFeature> features,
                       List<TagRelation> relations, List<Reason> reasons, List<ReasonOption> reasonOptions,
                       List<IndependentOption> independentOptions, List<FeaturePolicy> policies) {}

    private final Rows rows;
    private final Map<String, Menu> menuByKey;
    private final Map<String, Menu> menuByCatalogKey;
    private final Map<String, Family> familyByKey;
    private final Map<String, FeatureTag> tagById;
    private final Map<String, Reason> reasonById;
    private final Map<String, Map<String, MenuFeature>> featureByMenu;
    private final Map<String, Set<String>> ancestors;
    private final Map<String, FeaturePolicy> policyByMenu;

    public CatalogSnapshot(Rows rows) {
        this.rows = copy(rows);
        menuByKey = index(this.rows.menus(), Menu::canonicalKey, "menu canonical_key");
        menuByCatalogKey = index(this.rows.menus(), Menu::catalogKey, "menu catalog_key");
        familyByKey = index(this.rows.families(), Family::familyKey, "family_key");
        tagById = index(this.rows.tags(), FeatureTag::tagId, "tag_id");
        reasonById = index(this.rows.reasons(), Reason::reasonId, "reason_id");
        policyByMenu = index(this.rows.policies(), FeaturePolicy::canonicalKey, "policy menu");
        Map<String, Map<String, MenuFeature>> features = new HashMap<>();
        for (MenuFeature f : this.rows.features()) {
            if (features.computeIfAbsent(f.canonicalKey(), k -> new LinkedHashMap<>()).put(f.tagId(), f) != null) {
                throw new IllegalStateException("duplicate menu feature: " + f.canonicalKey() + "/" + f.tagId());
            }
        }
        featureByMenu = features;
        ancestors = closeIsA(this.rows.relations(), tagById.keySet());
        validate();
    }

    public Rows rows() { return rows; }
    public String version() { return rows.version(); }

    // ------------------------------------------------------------------ 메뉴·계열

    public List<Menu> menus() { return rows.menus(); }
    public Optional<Menu> menu(String canonicalKey) { return Optional.ofNullable(menuByKey.get(canonicalKey)); }
    public Optional<Menu> menuByCatalogKey(String catalogKey) { return Optional.ofNullable(menuByCatalogKey.get(catalogKey)); }
    public List<Family> families() { return rows.families(); }
    public Optional<Family> family(String familyKey) { return Optional.ofNullable(familyByKey.get(familyKey)); }

    public List<Menu> familyMenus(String familyKey) {
        return rows.menus().stream().filter(m -> m.familyKey().equals(familyKey)).toList();
    }

    public List<Alias> aliases() { return rows.aliases(); }
    public List<ExpandCandidate> expandCandidates() { return rows.expandCandidates(); }

    // ------------------------------------------------------------------ 특징·이유

    public Map<String, FeatureTag> tags() { return tagById; }
    public Map<String, Reason> reasons() { return reasonById; }
    public List<TagRelation> relations() { return rows.relations(); }

    public FeatureState state(String canonicalKey, String tagId) {
        MenuFeature f = featureByMenu.getOrDefault(canonicalKey, Map.of()).get(tagId);
        if (f == null) throw new IllegalArgumentException("no feature row: " + canonicalKey + "/" + tagId);
        return f.state();
    }

    /** 메뉴의 특징 전체(59개)를 menu_features.tsv 순서대로. */
    public List<MenuFeature> features(String canonicalKey) {
        return List.copyOf(featureByMenu.getOrDefault(canonicalKey, Map.of()).values());
    }

    /** IS_A 관계를 따라 올라간 모든 상위 특징 (예: raw_fish → fish, raw, seafood_all). 자기 자신은 빼고. */
    public Set<String> ancestors(String tagId) { return ancestors.getOrDefault(tagId, Set.of()); }

    public List<ReasonOption> reasonOptions(String canonicalKey, Polarity polarity) {
        return rows.reasonOptions().stream()
                .filter(o -> o.canonicalKey().equals(canonicalKey) && o.polarity() == polarity)
                .sorted(Comparator.comparingInt(ReasonOption::displayOrder))
                .toList();
    }

    public List<IndependentOption> independentOptions(String canonicalKey) {
        return rows.independentOptions().stream().filter(o -> o.canonicalKey().equals(canonicalKey)).toList();
    }

    public Optional<FeaturePolicy> policy(String canonicalKey) { return Optional.ofNullable(policyByMenu.get(canonicalKey)); }

    // ------------------------------------------------------------------ 검사

    private void validate() {
        for (Menu m : rows.menus()) {
            require(familyByKey.containsKey(m.familyKey()), "menu family missing: " + m.catalogKey());
            require(familyByKey.get(m.familyKey()).displayCategory() == m.displayCategory(),
                    "menu/family category differ: " + m.catalogKey());
            require(featureByMenu.getOrDefault(m.canonicalKey(), Map.of()).size() == tagById.size(),
                    "feature matrix incomplete: " + m.catalogKey());
            require(policyByMenu.containsKey(m.canonicalKey()), "policy missing: " + m.catalogKey());
        }
        require(featureByMenu.size() == menuByKey.size(), "features for unknown menu");
        for (MenuFeature f : rows.features()) {
            require(menuByKey.containsKey(f.canonicalKey()) && tagById.containsKey(f.tagId()), "bad feature " + f);
        }
        for (TagRelation r : rows.relations()) {
            require(tagById.containsKey(r.fromTag()) && tagById.containsKey(r.toTag()), "bad relation " + r);
        }
        for (Reason r : rows.reasons()) {
            require(r.tagId() == null || tagById.containsKey(r.tagId()), "bad reason tag " + r.reasonId());
            require(r.effectTagId() == null || tagById.containsKey(r.effectTagId()), "bad reason effect " + r.reasonId());
        }
        Set<String> optionKeys = new HashSet<>();
        for (ReasonOption o : rows.reasonOptions()) {
            require(menuByKey.containsKey(o.canonicalKey()), "option for unknown menu " + o);
            require(reasonById.containsKey(o.reasonId()), "option for unknown reason " + o);
            require(o.effectTagId() == null || tagById.containsKey(o.effectTagId()), "bad option effect " + o);
            require(o.strictTargetTag() == null || tagById.containsKey(o.strictTargetTag()), "bad strict tag " + o);
            require(optionKeys.add(o.canonicalKey() + "|" + o.polarity() + "|" + o.reasonId()), "duplicate option " + o);
            require(optionKeys.add(o.canonicalKey() + "|" + o.polarity() + "|#" + o.displayOrder()), "duplicate order " + o);
        }
        for (IndependentOption o : rows.independentOptions()) {
            require(menuByKey.containsKey(o.canonicalKey()) && tagById.containsKey(o.effectTagId()), "bad independent " + o);
        }
        for (Alias a : rows.aliases()) require(menuByKey.containsKey(a.canonicalKey()), "alias for unknown menu " + a);
        for (ExpandCandidate e : rows.expandCandidates()) {
            Menu m = menuByKey.get(e.canonicalKey());
            require(m != null && m.familyKey().equals(e.familyKey()), "bad expand candidate " + e);
            require(familyByKey.get(e.familyKey()).expandEnabled(), "expand on disabled family " + e);
        }
    }

    private static void require(boolean ok, String message) {
        if (!ok) throw new IllegalStateException("catalog: " + message);
    }

    private static <T> Map<String, T> index(List<T> list, Function<T, String> key, String what) {
        Map<String, T> map = new LinkedHashMap<>();
        for (T t : list) {
            if (map.put(key.apply(t), t) != null) throw new IllegalStateException("catalog: duplicate " + what + " " + key.apply(t));
        }
        return Collections.unmodifiableMap(map);
    }

    private static Map<String, Set<String>> closeIsA(List<TagRelation> relations, Set<String> tags) {
        Map<String, Set<String>> parents = new HashMap<>();
        for (TagRelation r : relations) {
            if (r.relation() == TagRelationType.IS_A) parents.computeIfAbsent(r.fromTag(), k -> new HashSet<>()).add(r.toTag());
        }
        Map<String, Set<String>> closed = new HashMap<>();
        for (String tag : tags) {
            Set<String> seen = new TreeSet<>();
            Deque<String> todo = new ArrayDeque<>(parents.getOrDefault(tag, Set.of()));
            while (!todo.isEmpty()) {
                String next = todo.pop();
                if (seen.add(next)) todo.addAll(parents.getOrDefault(next, Set.of()));
            }
            if (!seen.isEmpty()) closed.put(tag, Collections.unmodifiableSet(seen));
        }
        return closed;
    }

    private static Rows copy(Rows r) {
        return new Rows(r.version(), List.copyOf(r.menus()), List.copyOf(r.families()), List.copyOf(r.aliases()),
                List.copyOf(r.expandCandidates()), List.copyOf(r.tags()), List.copyOf(r.features()),
                List.copyOf(r.relations()), List.copyOf(r.reasons()), List.copyOf(r.reasonOptions()),
                List.copyOf(r.independentOptions()), List.copyOf(r.policies()));
    }

    /** 대분류별 메뉴 수 (검사·리포트용). */
    public Map<DisplayCategory, Long> countByCategory() {
        return rows.menus().stream().collect(Collectors.groupingBy(Menu::displayCategory,
                () -> new EnumMap<>(DisplayCategory.class), Collectors.counting()));
    }
}
