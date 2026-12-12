package com.todaymeokkit.builder;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;

/**
 * catalog 명령의 입력: data/catalog의 음식 카탈로그 v0.3.1 + 특징·이유 TSV 11개 (docs/CONTRACT.md §2).
 * 읽으면서 형식·참조 무결성·값 범위를 검사하고, 문제를 모두 모아 한 번에 알린다.
 * 앱의 TsvCatalogReader와 같은 규칙을 따로 구현했다. 두 구현이 같은 결과를 내는지는
 * 앱의 공통 계약 테스트(DB에서 읽은 행 == TSV 행)가 확인한다.
 */
public final class CatalogSource {
    public static final String VERSION = "v0.3.1";

    /** 파일 → 필수 열. 열 순서는 상관없고 이름으로 찾는다. */
    static final Map<String, List<String>> FILES = new LinkedHashMap<>();
    static {
        FILES.put("menu_catalog.tsv", List.of("menu_key", "family_id", "name_ko", "name_en", "display_category", "active",
                "grid_eligible", "existing_db_id", "existing_canonical_key", "original_category", "source_ref",
                "mapping_status", "suggested_legacy_category", "image_status", "feature_status", "variant_weight",
                "exposure_group", "image_note", "expand_eligible", "expand_order", "search_eligible"));
        FILES.put("menu_families.tsv", List.of("family_id", "family_name_ko", "display_category", "selection_type",
                "is_fixed", "exposure_group", "grid_available", "expand_enabled"));
        FILES.put("expand_candidates.tsv", List.of("family_id", "menu_key", "name_ko", "display_order"));
        FILES.put("menu_alias_suggestions.tsv", List.of("alias", "menu_key", "name_ko", "existing_key_collision", "status"));
        FILES.put("feature_dictionary.tsv", List.of("tag_id", "category", "name_ko", "name_en", "kind", "review_status",
                "strict_avoidance_enabled", "strict_label_ko", "strict_label_en"));
        FILES.put("menu_features.tsv", List.of("menu_key", "tag_id", "state", "basis", "review_status"));
        FILES.put("tag_relations.tsv", List.of("from_tag", "to_tag", "relation", "rule"));
        FILES.put("reason_dictionary.tsv", List.of("reason_id", "tag_id", "polarity", "label_ko", "label_en", "generalize",
                "review_status", "effect_tag_id", "effect_direction", "effect_scope"));
        FILES.put("menu_reason_options.tsv", List.of("menu_key", "polarity", "display_order", "reason_id", "review_status",
                "label_ko_override", "label_en_override", "strict_eligible", "veto_effect", "veto_label_ko", "veto_label_en",
                "strict_label_ko", "strict_label_en", "strict_target_tag", "priority_class", "effect_tag_id",
                "effect_direction", "effect_scope"));
        FILES.put("menu_feature_policy.tsv", List.of("menu_key", "spicy_operational", "crustacean_prompt_eligible",
                "crustacean_recipe_variable", "eating_effort_prompt_candidate", "allergy_safety_verified",
                "odor_transfer_prompt_candidate", "self_cooking_prompt_candidate"));
        FILES.put("menu_independent_options.tsv", List.of("menu_key", "option_id", "label_ko", "label_en", "allowed_opinions",
                "requires_reason_id", "effect_tag_id", "effect_direction", "scope", "default_checked", "safety_verified"));
    }

    static final Map<String, String> DISPLAY_CATEGORY = Map.of("한식", "KOREAN", "중식", "CHINESE", "일식", "JAPANESE",
            "양식", "WESTERN", "분식", "BUNSIK", "치킨·버거", "CHICKEN_BURGER", "기타", "OTHER");
    static final Set<String> LEGACY_CATEGORY = Set.of("KOREAN", "CHINESE", "JAPANESE", "WESTERN", "OTHER");

    public static final class InvalidCatalogException extends Exception {
        public final List<String> problems;
        InvalidCatalogException(List<String> problems) {
            super("카탈로그 검사 실패 " + problems.size() + "건: " + problems.subList(0, Math.min(5, problems.size())));
            this.problems = List.copyOf(problems);
        }
    }

    /** 파일 이름 → 행(열 이름 → 값, 빈 칸은 null). 원본 행 순서 그대로. */
    final Map<String, List<Map<String, String>>> tables = new LinkedHashMap<>();
    /** 파일 이름 → SHA-256 (리포트·재현용). */
    final Map<String, String> sha256 = new LinkedHashMap<>();
    /** menu_key → canonical_key (기존 메뉴는 existing_canonical_key, 신규는 이름 정규화). */
    final Map<String, String> canonicalOf = new LinkedHashMap<>();

    private CatalogSource() {}

    public static CatalogSource read(Path dir) throws IOException, InvalidCatalogException {
        CatalogSource s = new CatalogSource();
        List<String> problems = new ArrayList<>();
        for (var e : FILES.entrySet()) {
            Path file = dir.resolve(e.getKey());
            if (!Files.isRegularFile(file)) { problems.add(e.getKey() + ": 파일이 없습니다"); continue; }
            byte[] bytes = Files.readAllBytes(file);
            s.sha256.put(e.getKey(), sha256(bytes));
            s.tables.put(e.getKey(), parse(e.getKey(), new String(bytes, StandardCharsets.UTF_8), e.getValue(), problems));
        }
        if (problems.isEmpty()) s.validate(problems);
        if (!problems.isEmpty()) throw new InvalidCatalogException(problems);
        return s;
    }

    List<Map<String, String>> rows(String file) { return tables.get(file); }

    static String appKey(String name) {
        return Names.display(name).toLowerCase(Locale.ROOT); // 앱 MenuKeys.normalize와 같은 규칙
    }

    private static List<Map<String, String>> parse(String file, String text, List<String> required, List<String> problems) {
        if (text.startsWith("﻿")) text = text.substring(1);
        String[] lines = text.split("\r?\n", -1);
        List<String> header = List.of(lines[0].split("\t", -1));
        for (String col : required) if (!header.contains(col)) problems.add(file + ": 열 없음 " + col);
        List<Map<String, String>> rows = new ArrayList<>();
        for (int i = 1; i < lines.length; i++) {
            if (lines[i].isEmpty()) continue;
            String[] cells = lines[i].split("\t", -1);
            if (cells.length != header.size()) { problems.add(file + ":" + (i + 1) + " 칸 수가 머리글과 다릅니다"); continue; }
            Map<String, String> row = new HashMap<>();
            for (int c = 0; c < cells.length; c++) row.put(header.get(c), cells[c].isEmpty() ? null : cells[c]);
            row.put("#line", String.valueOf(i + 1));
            rows.add(row);
        }
        return rows;
    }

    private void validate(List<String> p) {
        Set<String> families = new HashSet<>(), tags = new HashSet<>(), reasons = new HashSet<>();
        Map<String, String> familyCategory = new HashMap<>();
        Set<String> expandFamilies = new HashSet<>();
        for (var r : rows("menu_families.tsv")) {
            String at = "menu_families.tsv:" + r.get("#line");
            if (!families.add(r.get("family_id"))) p.add(at + " family_id 중복 " + r.get("family_id"));
            familyCategory.put(r.get("family_id"), r.get("display_category"));
            need(p, at, r, "family_id", "family_name_ko", "display_category", "selection_type", "exposure_group");
            oneOf(p, at, r.get("display_category"), DISPLAY_CATEGORY.keySet());
            bools(p, at, r, "is_fixed", "grid_available", "expand_enabled");
            if ("1".equals(r.get("expand_enabled"))) expandFamilies.add(r.get("family_id"));
        }
        Map<String, Integer> fixedPerCategory = new HashMap<>();
        rows("menu_families.tsv").stream().filter(r -> "1".equals(r.get("is_fixed")))
                .forEach(r -> fixedPerCategory.merge(r.get("display_category"), 1, Integer::sum));
        for (String c : DISPLAY_CATEGORY.keySet()) {
            if (fixedPerCategory.getOrDefault(c, 0) != 3) p.add("menu_families.tsv: " + c + " 고정 계열이 3개가 아닙니다");
        }

        Set<String> canonical = new HashSet<>();
        for (var r : rows("menu_catalog.tsv")) {
            String at = "menu_catalog.tsv:" + r.get("#line");
            need(p, at, r, "menu_key", "family_id", "name_ko", "display_category", "suggested_legacy_category",
                    "mapping_status", "image_status", "feature_status", "variant_weight", "exposure_group");
            String key = r.get("existing_canonical_key") != null ? r.get("existing_canonical_key") : appKey(r.get("name_ko"));
            if (canonicalOf.put(r.get("menu_key"), key) != null) p.add(at + " menu_key 중복 " + r.get("menu_key"));
            if (!canonical.add(key)) p.add(at + " canonical_key 중복 " + key);
            if (!families.contains(r.get("family_id"))) p.add(at + " 없는 계열 " + r.get("family_id"));
            else if (!Objects.equals(familyCategory.get(r.get("family_id")), r.get("display_category"))) {
                p.add(at + " 계열과 대분류가 다릅니다");
            }
            oneOf(p, at, r.get("suggested_legacy_category"), LEGACY_CATEGORY);
            bools(p, at, r, "active", "grid_eligible", "expand_eligible", "search_eligible");
            ints(p, at, r, "variant_weight", "expand_order", "existing_db_id");
            if (r.get("name_ko") != null && r.get("name_ko").length() > 60) p.add(at + " 이름이 60자를 넘습니다");
        }

        Set<String> expandSeen = new HashSet<>();
        for (var r : rows("expand_candidates.tsv")) {
            String at = "expand_candidates.tsv:" + r.get("#line");
            menu(p, at, r);
            if (!expandFamilies.contains(r.get("family_id"))) p.add(at + " 펼침 계열이 아닙니다 " + r.get("family_id"));
            expandSeen.add(r.get("menu_key"));
            var m = menuRow(r.get("menu_key"));
            if (m != null && (!"1".equals(m.get("expand_eligible")) || !Objects.equals(m.get("expand_order"), r.get("display_order"))
                    || !Objects.equals(m.get("family_id"), r.get("family_id")))) {
                p.add(at + " menu_catalog의 펼침 정보(expand_eligible/expand_order/family)와 다릅니다");
            }
        }
        rows("menu_catalog.tsv").stream().filter(r -> "1".equals(r.get("expand_eligible")) && !expandSeen.contains(r.get("menu_key")))
                .forEach(r -> p.add("menu_catalog.tsv:" + r.get("#line") + " expand_candidates에 없는 펼침 메뉴"));

        Set<String> aliasKeys = new HashSet<>();
        for (var r : rows("menu_alias_suggestions.tsv")) {
            String at = "menu_alias_suggestions.tsv:" + r.get("#line");
            menu(p, at, r);
            String a = r.get("alias");
            if (a == null || !a.equals(appKey(a))) p.add(at + " 별칭은 정규화된 표기여야 합니다: " + a);
            else if (!aliasKeys.add(a)) p.add(at + " 별칭 중복 " + a);
            else if (canonical.contains(a) && !a.equals(canonicalOf.get(r.get("menu_key")))) p.add(at + " 다른 메뉴의 정식 키와 같은 별칭 " + a);
            need(p, at, r, "status");
        }

        for (var r : rows("feature_dictionary.tsv")) {
            String at = "feature_dictionary.tsv:" + r.get("#line");
            if (!tags.add(r.get("tag_id"))) p.add(at + " tag_id 중복");
            need(p, at, r, "tag_id", "category", "name_ko", "name_en", "kind", "review_status");
            bools(p, at, r, "strict_avoidance_enabled");
        }
        Set<String> featurePairs = new HashSet<>();
        for (var r : rows("menu_features.tsv")) {
            String at = "menu_features.tsv:" + r.get("#line");
            menu(p, at, r);
            if (!tags.contains(r.get("tag_id"))) p.add(at + " 없는 특징 " + r.get("tag_id"));
            oneOf(p, at, r.get("state"), Set.of("TYPICAL_PRESENT", "DERIVED_PRESENT", "TYPICAL_ABSENT", "UNKNOWN"));
            need(p, at, r, "basis", "review_status");
            if (r.get("basis") != null && r.get("basis").length() > 255) p.add(at + " basis가 255자를 넘습니다");
            if (!featurePairs.add(r.get("menu_key") + "|" + r.get("tag_id"))) p.add(at + " 중복");
        }
        if (featurePairs.size() != canonicalOf.size() * tags.size()) p.add("menu_features.tsv: 메뉴 × 특징 행렬이 완전하지 않습니다");

        for (var r : rows("tag_relations.tsv")) {
            String at = "tag_relations.tsv:" + r.get("#line");
            if (!tags.contains(r.get("from_tag")) || !tags.contains(r.get("to_tag"))) p.add(at + " 없는 특징");
            oneOf(p, at, r.get("relation"), Set.of("IS_A", "RELATED", "OPPOSITE_AXIS"));
        }
        for (var r : rows("reason_dictionary.tsv")) {
            String at = "reason_dictionary.tsv:" + r.get("#line");
            if (!reasons.add(r.get("reason_id"))) p.add(at + " reason_id 중복");
            tagOrNull(p, at, tags, r.get("tag_id"));
            tagOrNull(p, at, tags, r.get("effect_tag_id"));
            oneOf(p, at, r.get("polarity"), Set.of("positive", "negative"));
            oneOf(p, at, r.get("effect_direction"), Set.of("PREFER", "AVOID", "RECENT_FAMILY"));
            oneOf(p, at, r.get("effect_scope"), Set.of("FEATURE", "ROOM_FAMILY"));
            bools(p, at, r, "generalize");
        }
        Set<String> optionKeys = new HashSet<>();
        for (var r : rows("menu_reason_options.tsv")) {
            String at = "menu_reason_options.tsv:" + r.get("#line");
            menu(p, at, r);
            if (!reasons.contains(r.get("reason_id"))) p.add(at + " 없는 이유 " + r.get("reason_id"));
            tagOrNull(p, at, tags, r.get("effect_tag_id"));
            tagOrNull(p, at, tags, r.get("strict_target_tag"));
            oneOf(p, at, r.get("polarity"), Set.of("positive", "negative"));
            oneOf(p, at, r.get("veto_effect"), Set.of("NONE", "DIRECT", "CHECK"));
            oneOf(p, at, r.get("priority_class"), Set.of("NORMAL", "MEAL_DESIRE"));
            oneOf(p, at, r.get("effect_direction"), Set.of("PREFER", "AVOID", "RECENT_FAMILY"));
            oneOf(p, at, r.get("effect_scope"), Set.of("FEATURE", "ROOM_FAMILY"));
            bools(p, at, r, "strict_eligible");
            ints(p, at, r, "display_order");
            String base = r.get("menu_key") + "|" + r.get("polarity") + "|";
            if (!optionKeys.add(base + r.get("reason_id")) || !optionKeys.add(base + "#" + r.get("display_order"))) p.add(at + " 중복");
        }
        Set<String> policyMenus = new HashSet<>();
        for (var r : rows("menu_feature_policy.tsv")) {
            String at = "menu_feature_policy.tsv:" + r.get("#line");
            menu(p, at, r);
            policyMenus.add(r.get("menu_key"));
            bools(p, at, r, "spicy_operational", "crustacean_prompt_eligible", "crustacean_recipe_variable",
                    "eating_effort_prompt_candidate", "allergy_safety_verified", "odor_transfer_prompt_candidate",
                    "self_cooking_prompt_candidate");
        }
        if (!policyMenus.equals(canonicalOf.keySet())) p.add("menu_feature_policy.tsv: 모든 메뉴에 한 줄씩 있어야 합니다");
        for (var r : rows("menu_independent_options.tsv")) {
            String at = "menu_independent_options.tsv:" + r.get("#line");
            menu(p, at, r);
            if (!tags.contains(r.get("effect_tag_id"))) p.add(at + " 없는 특징 " + r.get("effect_tag_id"));
            if (r.get("requires_reason_id") != null && !reasons.contains(r.get("requires_reason_id"))) p.add(at + " 없는 이유");
            for (String o : Objects.requireNonNullElse(r.get("allowed_opinions"), "").split(" ")) {
                oneOf(p, at, o, Set.of("GENERAL_DISLIKE", "ABSOLUTE_EXCLUDE"));
            }
            bools(p, at, r, "default_checked", "safety_verified");
        }
    }

    Map<String, String> menuRow(String menuKey) {
        return rows("menu_catalog.tsv").stream().filter(r -> menuKey != null && menuKey.equals(r.get("menu_key"))).findFirst().orElse(null);
    }

    private void menu(List<String> p, String at, Map<String, String> r) {
        if (!canonicalOf.containsKey(r.get("menu_key"))) p.add(at + " 없는 메뉴 " + r.get("menu_key"));
    }

    private static void tagOrNull(List<String> p, String at, Set<String> tags, String tag) {
        if (tag != null && !tags.contains(tag)) p.add(at + " 없는 특징 " + tag);
    }

    private static void need(List<String> p, String at, Map<String, String> r, String... cols) {
        for (String c : cols) if (r.get(c) == null) p.add(at + " 빈 값 " + c);
    }

    private static void oneOf(List<String> p, String at, String v, Set<String> allowed) {
        if (v == null || !allowed.contains(v)) p.add(at + " 허용되지 않는 값 " + v);
    }

    private static void bools(List<String> p, String at, Map<String, String> r, String... cols) {
        for (String c : cols) if (!"0".equals(r.get(c)) && !"1".equals(r.get(c))) p.add(at + " " + c + "는 0/1이어야 합니다");
    }

    private static void ints(List<String> p, String at, Map<String, String> r, String... cols) {
        for (String c : cols) {
            String v = r.get(c);
            if (v != null && !v.matches("\\d{1,6}")) p.add(at + " " + c + "는 숫자여야 합니다");
        }
    }

    private static String sha256(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
