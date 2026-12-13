package com.todaymeokkit.builder;

import java.sql.*;
import java.util.*;

/**
 * catalog --apply: 음식 카탈로그를 V4·V5 테이블에 반영한다 (docs/CONTRACT.md §2).
 * <ul>
 *   <li>단일 트랜잭션. 하나라도 실패하면 전부 롤백</li>
 *   <li>메뉴: canonical_key로 찾아 UPDATE, 없으면 INSERT(source_ref 'catalog:<버전>:<menu_key>'). 바뀐 값이 없으면 쓰지 않는다</li>
 *   <li>카탈로그 밖 데이터 메뉴(대표 메뉴·공공데이터 Builder·이전 카탈로그)는 active=FALSE로만 바꾼다. <b>지우지 않는다</b>.
 *       사용자가 만든 메뉴(그 밖의 source_ref)는 건드리지 않는다</li>
 *   <li>계열: upsert, 지우지 않는다. 별칭: 추가하거나 카탈로그 상태만 갱신, 다른 메뉴의 별칭이면 중단</li>
 *   <li>특징·이유·관계·정책(카탈로그에서 파생되고 사용자 데이터가 참조하지 않는 표)은 내용이 다를 때만 통째로 다시 쓴다</li>
 *   <li>같은 입력으로 다시 실행하면 아무것도 바꾸지 않는다(멱등)</li>
 * </ul>
 */
public final class CatalogApplier {
    static final String SOURCE_PREFIX = "catalog:";
    /** 비활성 대상: 데이터 프로그램이 넣은 메뉴. 사용자 데이터(group: 등)는 제외. */
    static final String DATA_MENU = "(source_ref LIKE 'default:%' OR source_ref LIKE 'mfds-nutri-std:%' OR source_ref LIKE 'catalog:%' OR catalog_key IS NOT NULL)";

    public record Summary(int menusInserted, int menusUpdated, int menusUnchanged, int menusInactivated,
                          int menusRemovedFromCatalog, int otherMenusUntouched,
                          int familiesInserted, int familiesUpdated, int familiesUnchanged,
                          int aliasesInserted, int aliasesUpdated, int aliasesUnchanged, int aliasesCleared,
                          boolean derivedReplaced, Map<String, Integer> derivedRows) {
        public boolean nothingChanged() {
            return menusInserted + menusUpdated + menusInactivated + menusRemovedFromCatalog + familiesInserted
                    + familiesUpdated + aliasesInserted + aliasesUpdated + aliasesCleared == 0 && !derivedReplaced;
        }
    }

    public static final class ConflictException extends Exception {
        public final List<String> conflicts;
        ConflictException(List<String> conflicts) {
            super("기존 데이터와 충돌해 적용을 중단했습니다: " + conflicts);
            this.conflicts = List.copyOf(conflicts);
        }
    }

    private CatalogApplier() {}

    public static Summary apply(Connection c, CatalogSource src) throws SQLException, ConflictException {
        boolean auto = c.getAutoCommit();
        c.setAutoCommit(false);
        c.setTransactionIsolation(Connection.TRANSACTION_READ_COMMITTED);
        try {
            Summary s = applyInTransaction(c, src);
            c.commit();
            return s;
        } catch (SQLException | ConflictException | RuntimeException e) {
            c.rollback();
            throw e;
        } finally {
            c.setAutoCommit(auto);
        }
    }

    /** 단계별 건수. 단계 메서드가 채우고 마지막에 Summary로 바꾼다. */
    private static final class Counts {
        int menuIns, menuUpd, menuSame, inactivated, removed, untouched;
        int famIns, famUpd, famSame;
        int aliasIns, aliasUpd, aliasSame, aliasCleared;
        boolean derivedReplaced;
        Map<String, Integer> derivedRows = new LinkedHashMap<>();

        Summary summary() {
            return new Summary(menuIns, menuUpd, menuSame, inactivated, removed, untouched, famIns, famUpd, famSame,
                    aliasIns, aliasUpd, aliasSame, aliasCleared, derivedReplaced, derivedRows);
        }
    }

    private static final String MENU_COLS = "name, name_en, category, catalog_key, family_key, display_category, active, "
            + "grid_eligible, search_eligible, expand_eligible, expand_order, variant_weight, exposure_group, mapping_status, "
            + "original_category, image_status, image_note, feature_status, catalog_version, legacy_db_id, catalog_source_ref";

    private static Summary applyInTransaction(Connection c, CatalogSource src) throws SQLException, ConflictException {
        Counts n = new Counts();
        applyFamilies(c, src, n);
        Map<String, Long> ids = applyMenus(c, src, n);
        applyCatalogOrder(c, src, ids, n);
        n.inactivated = exec(c, "UPDATE menu SET active = FALSE WHERE catalog_order IS NULL AND active = TRUE AND " + DATA_MENU);
        n.untouched = Integer.parseInt(query(c, "SELECT COUNT(*) FROM menu WHERE catalog_order IS NULL AND active = TRUE AND NOT "
                + DATA_MENU).get(0).get(0));
        applyAliases(c, src, ids, n);
        applyDerived(c, src, ids, n);
        return n.summary();
    }

    /** 계열 upsert. 카탈로그에서 빠진 계열은 지우지 않고 순서만 0으로(앱이 읽지 않음, 방 기록이 참조할 수 있음). */
    private static void applyFamilies(Connection c, CatalogSource src, Counts n) throws SQLException {
        Map<String, List<String>> existing = new HashMap<>();
        for (List<String> row : query(c, "SELECT family_key, name_ko, display_category, selection_type, is_fixed, exposure_group, "
                + "grid_available, expand_enabled, display_order FROM menu_family FOR UPDATE")) {
            existing.put(row.get(0), row);
        }
        Set<String> wanted = new HashSet<>();
        try (PreparedStatement up = c.prepareStatement("INSERT INTO menu_family (family_key, name_ko, display_category, "
                + "selection_type, is_fixed, exposure_group, grid_available, expand_enabled, display_order) VALUES (?,?,?,?,?,?,?,?,?) "
                + "ON DUPLICATE KEY UPDATE name_ko=VALUES(name_ko), display_category=VALUES(display_category), "
                + "selection_type=VALUES(selection_type), is_fixed=VALUES(is_fixed), exposure_group=VALUES(exposure_group), "
                + "grid_available=VALUES(grid_available), expand_enabled=VALUES(expand_enabled), display_order=VALUES(display_order)")) {
            int order = 0;
            for (var r : src.rows("menu_families.tsv")) {
                List<String> want = Arrays.asList(r.get("family_id"), r.get("family_name_ko"),
                        CatalogSource.DISPLAY_CATEGORY.get(r.get("display_category")), r.get("selection_type"), r.get("is_fixed"),
                        r.get("exposure_group"), r.get("grid_available"), r.get("expand_enabled"), String.valueOf(++order));
                wanted.add(want.get(0));
                List<String> have = existing.get(want.get(0));
                if (want.equals(have)) { n.famSame++; continue; }
                bind(up, want);
                up.executeUpdate();
                if (have == null) n.famIns++; else n.famUpd++;
            }
        }
        for (var e : existing.entrySet()) {
            if (!wanted.contains(e.getKey()) && !"0".equals(e.getValue().get(8))) {
                exec(c, "UPDATE menu_family SET display_order = 0 WHERE family_key = ?", e.getKey());
                n.famUpd++;
            }
        }
    }

    /** 메뉴: canonical_key로 찾아 UPDATE, 없으면 INSERT. 값이 같으면 쓰지 않는다. canonical_key → menu.id를 돌려준다. */
    private static Map<String, Long> applyMenus(Connection c, CatalogSource src, Counts n) throws SQLException, ConflictException {
        List<String> conflicts = new ArrayList<>();
        Map<String, String> canonicalByCatalogKey = new HashMap<>();
        for (List<String> row : query(c, "SELECT catalog_key, canonical_key FROM menu WHERE catalog_key IS NOT NULL FOR UPDATE")) {
            canonicalByCatalogKey.put(row.get(0), row.get(1));
        }
        Map<String, Long> ids = new HashMap<>();
        try (PreparedStatement find = c.prepareStatement("SELECT id, " + MENU_COLS + " FROM menu WHERE canonical_key = ? FOR UPDATE");
             PreparedStatement insert = c.prepareStatement("INSERT INTO menu (canonical_key, name, category, allergen_status, "
                     + "allergen_tags, source_ref) VALUES (?, ?, ?, 'UNKNOWN', JSON_ARRAY(), ?)", Statement.RETURN_GENERATED_KEYS);
             PreparedStatement update = c.prepareStatement("UPDATE menu SET " + MENU_COLS.replace(", ", "=?, ") + "=? WHERE id=?")) {
            for (var r : src.rows("menu_catalog.tsv")) {
                String key = src.canonicalOf.get(r.get("menu_key"));
                String holder = canonicalByCatalogKey.get(r.get("menu_key"));
                if (holder != null && !holder.equals(key)) {
                    conflicts.add(r.get("menu_key") + " 는 이미 다른 메뉴(" + holder + ")에 연결됨");
                    continue;
                }
                List<String> want = menuValues(r);
                find.setString(1, key);
                Long id = null;
                List<String> have = new ArrayList<>();
                try (ResultSet rs = find.executeQuery()) {
                    if (rs.next()) {
                        id = rs.getLong(1);
                        for (int i = 2; i <= 1 + want.size(); i++) have.add(rs.getString(i));
                    }
                }
                if (id == null) {
                    bind(insert, Arrays.asList(key, r.get("name_ko"), r.get("suggested_legacy_category"),
                            SOURCE_PREFIX + CatalogSource.VERSION + ":" + r.get("menu_key")));
                    insert.executeUpdate();
                    try (ResultSet keys = insert.getGeneratedKeys()) { keys.next(); id = keys.getLong(1); }
                    n.menuIns++;
                } else if (want.equals(have)) {
                    n.menuSame++;
                    ids.put(key, id);
                    continue;
                } else {
                    n.menuUpd++;
                }
                ids.put(key, id);
                List<String> params = new ArrayList<>(want);
                params.add(String.valueOf(id));
                bind(update, params);
                update.executeUpdate();
            }
        }
        if (!conflicts.isEmpty()) throw new ConflictException(conflicts);
        return ids;
    }

    /** MENU_COLS 순서의 값. */
    private static List<String> menuValues(Map<String, String> r) {
        return Arrays.asList(r.get("name_ko"), r.get("name_en"), r.get("suggested_legacy_category"),
                r.get("menu_key"), r.get("family_id"), CatalogSource.DISPLAY_CATEGORY.get(r.get("display_category")),
                r.get("active"), r.get("grid_eligible"), r.get("search_eligible"), r.get("expand_eligible"),
                r.get("expand_order"), r.get("variant_weight"), r.get("exposure_group"), r.get("mapping_status"),
                r.get("original_category"), r.get("image_status"), r.get("image_note"), r.get("feature_status"),
                CatalogSource.VERSION, r.get("existing_db_id"), r.get("source_ref"));
    }

    /** 카탈로그 순서: 바뀐 게 있으면 비우고 다시 쓴다(UNIQUE 충돌 방지). 이전 카탈로그에서 빠진 메뉴는 순서를 비운다. */
    private static void applyCatalogOrder(Connection c, CatalogSource src, Map<String, Long> ids, Counts n) throws SQLException {
        Map<String, Integer> wanted = new HashMap<>();
        int order = 0;
        for (var r : src.rows("menu_catalog.tsv")) wanted.put(src.canonicalOf.get(r.get("menu_key")), ++order);
        Map<String, Integer> current = new HashMap<>();
        for (List<String> row : query(c, "SELECT canonical_key, catalog_order FROM menu WHERE catalog_order IS NOT NULL")) {
            current.put(row.get(0), Integer.valueOf(row.get(1)));
            if (!wanted.containsKey(row.get(0))) n.removed++;
        }
        if (wanted.equals(current)) return;
        exec(c, "UPDATE menu SET catalog_order = NULL WHERE catalog_order IS NOT NULL");
        try (PreparedStatement ps = c.prepareStatement("UPDATE menu SET catalog_order = ? WHERE id = ?")) {
            for (var e : wanted.entrySet()) {
                ps.setInt(1, e.getValue());
                ps.setLong(2, ids.get(e.getKey()));
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    /** 별칭: 없으면 추가(catalog_added), 같은 메뉴면 상태만, 다른 메뉴의 별칭이면 중단. 빠진 카탈로그 별칭은 상태만 비운다. */
    private static void applyAliases(Connection c, CatalogSource src, Map<String, Long> ids, Counts n)
            throws SQLException, ConflictException {
        Map<String, List<String>> existing = new HashMap<>();
        for (List<String> row : query(c, "SELECT a.alias_key, m.canonical_key, a.catalog_status, a.catalog_order "
                + "FROM menu_alias a JOIN menu m ON m.id = a.menu_id FOR UPDATE")) {
            existing.put(row.get(0), row);
        }
        List<String> conflicts = new ArrayList<>();
        Set<String> wanted = new HashSet<>();
        try (PreparedStatement ins = c.prepareStatement("INSERT INTO menu_alias (alias_key, menu_id, catalog_status, catalog_order, "
                + "catalog_added) VALUES (?,?,?,?,TRUE)");
             PreparedStatement upd = c.prepareStatement("UPDATE menu_alias SET catalog_status = ?, catalog_order = ? WHERE alias_key = ?")) {
            int order = 0;
            for (var r : src.rows("menu_alias_suggestions.tsv")) {
                String alias = r.get("alias"), key = src.canonicalOf.get(r.get("menu_key"));
                String ord = String.valueOf(++order);
                wanted.add(alias);
                List<String> have = existing.get(alias);
                if (have == null) {
                    bind(ins, Arrays.asList(alias, String.valueOf(ids.get(key)), r.get("status"), ord));
                    ins.executeUpdate();
                    n.aliasIns++;
                } else if (!have.get(1).equals(key)) {
                    conflicts.add("별칭 " + alias + " 는 이미 다른 메뉴(" + have.get(1) + ")의 별칭");
                } else if (Objects.equals(have.get(2), r.get("status")) && Objects.equals(have.get(3), ord)) {
                    n.aliasSame++;
                } else {
                    bind(upd, Arrays.asList(r.get("status"), ord, alias));
                    upd.executeUpdate();
                    n.aliasUpd++;
                }
            }
        }
        if (!conflicts.isEmpty()) throw new ConflictException(conflicts);
        for (var e : existing.entrySet()) {
            if (e.getValue().get(2) != null && !wanted.contains(e.getKey())) {
                exec(c, "UPDATE menu_alias SET catalog_status = NULL, catalog_order = NULL WHERE alias_key = ?", e.getKey());
                n.aliasCleared++;
            }
        }
    }

    /** 특징·이유·관계·정책: 사용자 데이터가 참조하지 않는 파생 표라, 내용이 다를 때만 통째로 다시 쓴다. */
    private static void applyDerived(Connection c, CatalogSource src, Map<String, Long> ids, Counts n) throws SQLException {
        Map<String, List<List<String>>> want = derivedRows(src);
        want.forEach((k, v) -> n.derivedRows.put(k, v.size()));
        for (var e : DERIVED_SELECT.entrySet()) {
            if (!sorted(want.get(e.getKey())).equals(sorted(query(c, e.getValue())))) n.derivedReplaced = true;
        }
        if (!n.derivedReplaced) return;
        for (String t : List.of("menu_independent_option", "menu_reason_option", "menu_feature_policy", "menu_feature",
                "tag_relation", "reason", "feature_tag")) {
            exec(c, "DELETE FROM " + t);
        }
        insertAll(c, "INSERT INTO feature_tag (tag_id, category, name_ko, name_en, kind, review_status, strict_avoidance_enabled, "
                + "strict_label_ko, strict_label_en, display_order) VALUES (?,?,?,?,?,?,?,?,?,?)", want.get("feature_tag"), null);
        insertAll(c, "INSERT INTO tag_relation (from_tag, to_tag, relation, rule_note, display_order) VALUES (?,?,?,?,?)",
                want.get("tag_relation"), null);
        insertAll(c, "INSERT INTO reason (reason_id, tag_id, polarity, label_ko, label_en, generalize, review_status, "
                + "effect_tag_id, effect_direction, effect_scope, display_order) VALUES (?,?,?,?,?,?,?,?,?,?,?)", want.get("reason"), null);
        insertAll(c, "INSERT INTO menu_feature (menu_id, tag_id, state, basis, review_status) VALUES (?,?,?,?,?)",
                want.get("menu_feature"), ids);
        insertAll(c, "INSERT INTO menu_feature_policy (menu_id, spicy_operational, crustacean_prompt_eligible, "
                + "crustacean_recipe_variable, eating_effort_prompt_candidate, allergy_safety_verified, "
                + "odor_transfer_prompt_candidate, self_cooking_prompt_candidate) VALUES (?,?,?,?,?,?,?,?)",
                want.get("menu_feature_policy"), ids);
        insertAll(c, "INSERT INTO menu_reason_option (menu_id, polarity, reason_id, display_order, review_status, "
                + "label_ko_override, label_en_override, strict_eligible, veto_effect, veto_label_ko, veto_label_en, "
                + "strict_label_ko, strict_label_en, strict_target_tag, priority_class, effect_tag_id, effect_direction, "
                + "effect_scope) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)", want.get("menu_reason_option"), ids);
        insertAll(c, "INSERT INTO menu_independent_option (menu_id, option_id, label_ko, label_en, allowed_opinions, "
                + "requires_reason_id, effect_tag_id, effect_direction, scope, default_checked, safety_verified) "
                + "VALUES (?,?,?,?,?,?,?,?,?,?,?)", want.get("menu_independent_option"), ids);
    }

    /** DB에서 읽는 비교용 행. 메뉴는 canonical_key로 바꿔 읽는다(id는 환경마다 다름). 열 순서 = derivedRows와 같음. */
    private static final Map<String, String> DERIVED_SELECT = new LinkedHashMap<>();
    static {
        DERIVED_SELECT.put("feature_tag", "SELECT tag_id, category, name_ko, name_en, kind, review_status, strict_avoidance_enabled, "
                + "strict_label_ko, strict_label_en, display_order FROM feature_tag");
        DERIVED_SELECT.put("tag_relation", "SELECT from_tag, to_tag, relation, rule_note, display_order FROM tag_relation");
        DERIVED_SELECT.put("reason", "SELECT reason_id, tag_id, polarity, label_ko, label_en, generalize, review_status, "
                + "effect_tag_id, effect_direction, effect_scope, display_order FROM reason");
        DERIVED_SELECT.put("menu_feature", "SELECT m.canonical_key, f.tag_id, f.state, f.basis, f.review_status "
                + "FROM menu_feature f JOIN menu m ON m.id = f.menu_id");
        DERIVED_SELECT.put("menu_feature_policy", "SELECT m.canonical_key, p.spicy_operational, p.crustacean_prompt_eligible, "
                + "p.crustacean_recipe_variable, p.eating_effort_prompt_candidate, p.allergy_safety_verified, "
                + "p.odor_transfer_prompt_candidate, p.self_cooking_prompt_candidate FROM menu_feature_policy p JOIN menu m ON m.id = p.menu_id");
        DERIVED_SELECT.put("menu_reason_option", "SELECT m.canonical_key, o.polarity, o.reason_id, o.display_order, o.review_status, "
                + "o.label_ko_override, o.label_en_override, o.strict_eligible, o.veto_effect, o.veto_label_ko, o.veto_label_en, "
                + "o.strict_label_ko, o.strict_label_en, o.strict_target_tag, o.priority_class, o.effect_tag_id, o.effect_direction, "
                + "o.effect_scope FROM menu_reason_option o JOIN menu m ON m.id = o.menu_id");
        DERIVED_SELECT.put("menu_independent_option", "SELECT m.canonical_key, o.option_id, o.label_ko, o.label_en, o.allowed_opinions, "
                + "o.requires_reason_id, o.effect_tag_id, o.effect_direction, o.scope, o.default_checked, o.safety_verified "
                + "FROM menu_independent_option o JOIN menu m ON m.id = o.menu_id");
    }

    private static Map<String, List<List<String>>> derivedRows(CatalogSource src) {
        Map<String, List<List<String>>> out = new LinkedHashMap<>();
        List<List<String>> tags = new ArrayList<>();
        int i = 0;
        for (var r : src.rows("feature_dictionary.tsv")) {
            tags.add(Arrays.asList(r.get("tag_id"), r.get("category"), r.get("name_ko"), r.get("name_en"), r.get("kind"),
                    r.get("review_status"), r.get("strict_avoidance_enabled"), r.get("strict_label_ko"), r.get("strict_label_en"),
                    String.valueOf(++i)));
        }
        out.put("feature_tag", tags);
        List<List<String>> rel = new ArrayList<>();
        i = 0;
        for (var r : src.rows("tag_relations.tsv")) {
            rel.add(Arrays.asList(r.get("from_tag"), r.get("to_tag"), r.get("relation"), r.get("rule"), String.valueOf(++i)));
        }
        out.put("tag_relation", rel);
        List<List<String>> reasons = new ArrayList<>();
        i = 0;
        for (var r : src.rows("reason_dictionary.tsv")) {
            reasons.add(Arrays.asList(r.get("reason_id"), r.get("tag_id"), upper(r.get("polarity")), r.get("label_ko"),
                    r.get("label_en"), r.get("generalize"), r.get("review_status"), r.get("effect_tag_id"),
                    r.get("effect_direction"), r.get("effect_scope"), String.valueOf(++i)));
        }
        out.put("reason", reasons);
        List<List<String>> features = new ArrayList<>();
        for (var r : src.rows("menu_features.tsv")) {
            features.add(Arrays.asList(src.canonicalOf.get(r.get("menu_key")), r.get("tag_id"), r.get("state"), r.get("basis"),
                    r.get("review_status")));
        }
        out.put("menu_feature", features);
        List<List<String>> policies = new ArrayList<>();
        for (var r : src.rows("menu_feature_policy.tsv")) {
            policies.add(Arrays.asList(src.canonicalOf.get(r.get("menu_key")), r.get("spicy_operational"),
                    r.get("crustacean_prompt_eligible"), r.get("crustacean_recipe_variable"),
                    r.get("eating_effort_prompt_candidate"), r.get("allergy_safety_verified"),
                    r.get("odor_transfer_prompt_candidate"), r.get("self_cooking_prompt_candidate")));
        }
        out.put("menu_feature_policy", policies);
        List<List<String>> options = new ArrayList<>();
        for (var r : src.rows("menu_reason_options.tsv")) {
            options.add(Arrays.asList(src.canonicalOf.get(r.get("menu_key")), upper(r.get("polarity")), r.get("reason_id"),
                    r.get("display_order"), r.get("review_status"), r.get("label_ko_override"), r.get("label_en_override"),
                    r.get("strict_eligible"), r.get("veto_effect"), r.get("veto_label_ko"), r.get("veto_label_en"),
                    r.get("strict_label_ko"), r.get("strict_label_en"), r.get("strict_target_tag"), r.get("priority_class"),
                    r.get("effect_tag_id"), r.get("effect_direction"), r.get("effect_scope")));
        }
        out.put("menu_reason_option", options);
        List<List<String>> independent = new ArrayList<>();
        for (var r : src.rows("menu_independent_options.tsv")) {
            Set<String> allowed = new HashSet<>(List.of(r.get("allowed_opinions").split(" ")));
            // MySQL SET 값은 정의 순서(GENERAL_DISLIKE, ABSOLUTE_EXCLUDE)로 돌아온다
            String set = String.join(",", List.of("GENERAL_DISLIKE", "ABSOLUTE_EXCLUDE").stream().filter(allowed::contains).toList());
            independent.add(Arrays.asList(src.canonicalOf.get(r.get("menu_key")), r.get("option_id"), r.get("label_ko"),
                    r.get("label_en"), set, r.get("requires_reason_id"), r.get("effect_tag_id"), r.get("effect_direction"),
                    r.get("scope"), r.get("default_checked"), r.get("safety_verified")));
        }
        out.put("menu_independent_option", independent);
        return out;
    }

    // ---------------------------------------------------------------- JDBC 도우미

    private static String upper(String s) { return s == null ? null : s.toUpperCase(Locale.ROOT); }

    private static List<List<String>> sorted(List<List<String>> rows) {
        List<List<String>> copy = new ArrayList<>(rows);
        copy.sort(Comparator.comparing(row -> String.join("\u0001", row.stream().map(v -> v == null ? "\u0000" : v).toList())));
        return copy;
    }

    private static List<List<String>> query(Connection c, String sql) throws SQLException {
        List<List<String>> out = new ArrayList<>();
        try (Statement s = c.createStatement(); ResultSet rs = s.executeQuery(sql)) {
            int n = rs.getMetaData().getColumnCount();
            while (rs.next()) {
                List<String> row = new ArrayList<>(n);
                for (int i = 1; i <= n; i++) row.add(rs.getString(i));
                out.add(row);
            }
        }
        return out;
    }

    private static int exec(Connection c, String sql, String... params) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            bind(ps, Arrays.asList(params));
            return ps.executeUpdate();
        }
    }

    /** 첫 열이 canonical_key인 행은 ids로 menu_id를 바꿔 넣는다. */
    private static void insertAll(Connection c, String sql, List<List<String>> rows, Map<String, Long> ids) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            for (List<String> row : rows) {
                List<String> params = new ArrayList<>(row);
                if (ids != null) params.set(0, String.valueOf(ids.get(row.get(0))));
                bind(ps, params);
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    private static void bind(PreparedStatement ps, List<String> values) throws SQLException {
        for (int i = 0; i < values.size(); i++) {
            if (values.get(i) == null) ps.setNull(i + 1, Types.VARCHAR);
            else ps.setString(i + 1, values.get(i));
        }
    }
}
