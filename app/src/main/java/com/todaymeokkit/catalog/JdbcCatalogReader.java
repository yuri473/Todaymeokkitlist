package com.todaymeokkit.catalog;

import com.todaymeokkit.catalog.CatalogSnapshot.*;
import com.todaymeokkit.domain.MenuCategory;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Menu Data Builder의 catalog 명령이 DB에 반영한 카탈로그를 CatalogSnapshot으로 읽는다 (docs/CONTRACT.md §3.4).
 * TsvCatalogReader와 같은 레코드를 같은 순서로 만든다(공통 계약 테스트가 TSV 행과 같은지 확인).
 * <ul>
 *   <li>카탈로그 메뉴 = catalog_order가 있는 menu 행. 이름은 menu.name, 5분류는 menu.category</li>
 *   <li>계열·특징·관계·이유는 display_order 순, 별칭은 catalog_status가 있는 행의 catalog_order 순</li>
 *   <li>펼침 후보는 menu의 expand_eligible/expand_order에서 (계열 순서, expand_order)로 만든다</li>
 *   <li>메뉴별 행(특징·이유 선택지·정책·독립 체크)은 메뉴 순서를 따른다</li>
 * </ul>
 */
public final class JdbcCatalogReader {
    private JdbcCatalogReader() {}

    public static CatalogSnapshot read(JdbcTemplate jdbc) {
        List<String> versions = jdbc.queryForList(
                "SELECT DISTINCT catalog_version FROM menu WHERE catalog_order IS NOT NULL", String.class);
        if (versions.isEmpty()) {
            throw new IllegalStateException("DB에 음식 카탈로그가 없습니다. 먼저 'data-builder catalog --apply'로 반영하세요.");
        }
        if (versions.size() != 1) throw new IllegalStateException("카탈로그 버전이 섞여 있습니다: " + versions);

        List<Menu> menus = jdbc.query("SELECT canonical_key, catalog_key, family_key, name, name_en, display_category, "
                + "category, original_category, active, grid_eligible, search_eligible, expand_eligible, expand_order, "
                + "variant_weight, exposure_group, mapping_status, legacy_db_id, catalog_source_ref, image_status, "
                + "image_note, feature_status FROM menu WHERE catalog_order IS NOT NULL ORDER BY catalog_order",
                (rs, i) -> new Menu(rs.getString(1), rs.getString(2), rs.getString(3), rs.getString(4), rs.getString(5),
                        DisplayCategory.valueOf(rs.getString(6)), MenuCategory.valueOf(rs.getString(7)), rs.getString(8),
                        rs.getBoolean(9), rs.getBoolean(10), rs.getBoolean(11), rs.getBoolean(12), integer(rs, 13),
                        rs.getInt(14), rs.getString(15), rs.getString(16), longOrNull(rs, 17), rs.getString(18),
                        rs.getString(19), rs.getString(20), rs.getString(21)));

        List<Family> families = jdbc.query("SELECT family_key, name_ko, display_category, selection_type, is_fixed, "
                + "exposure_group, grid_available, expand_enabled FROM menu_family WHERE display_order > 0 ORDER BY display_order",
                (rs, i) -> new Family(rs.getString(1), rs.getString(2), DisplayCategory.valueOf(rs.getString(3)),
                        rs.getString(4), rs.getBoolean(5), rs.getString(6), rs.getBoolean(7), rs.getBoolean(8)));

        List<Alias> aliases = jdbc.query("SELECT a.alias_key, m.canonical_key, a.catalog_status FROM menu_alias a "
                + "JOIN menu m ON m.id = a.menu_id WHERE a.catalog_status IS NOT NULL ORDER BY a.catalog_order",
                (rs, i) -> new Alias(rs.getString(1), rs.getString(2), rs.getString(3)));

        List<ExpandCandidate> expand = jdbc.query("SELECT m.family_key, m.canonical_key, m.expand_order FROM menu m "
                + "JOIN menu_family f ON f.family_key = m.family_key "
                + "WHERE m.catalog_order IS NOT NULL AND m.expand_eligible ORDER BY f.display_order, m.expand_order",
                (rs, i) -> new ExpandCandidate(rs.getString(1), rs.getString(2), rs.getInt(3)));

        List<FeatureTag> tags = jdbc.query("SELECT tag_id, category, name_ko, name_en, kind, review_status, "
                + "strict_avoidance_enabled, strict_label_ko, strict_label_en FROM feature_tag ORDER BY display_order",
                (rs, i) -> new FeatureTag(rs.getString(1), rs.getString(2), rs.getString(3), rs.getString(4),
                        rs.getString(5), rs.getString(6), rs.getBoolean(7), rs.getString(8), rs.getString(9)));

        List<MenuFeature> features = jdbc.query("SELECT m.canonical_key, f.tag_id, f.state, f.basis, f.review_status "
                + "FROM menu_feature f JOIN menu m ON m.id = f.menu_id JOIN feature_tag t ON t.tag_id = f.tag_id "
                + "WHERE m.catalog_order IS NOT NULL ORDER BY m.catalog_order, t.display_order",
                (rs, i) -> new MenuFeature(rs.getString(1), rs.getString(2), FeatureState.valueOf(rs.getString(3)),
                        rs.getString(4), rs.getString(5)));

        List<TagRelation> relations = jdbc.query("SELECT from_tag, to_tag, relation, rule_note FROM tag_relation "
                + "ORDER BY display_order",
                (rs, i) -> new TagRelation(rs.getString(1), rs.getString(2), TagRelationType.valueOf(rs.getString(3)),
                        rs.getString(4)));

        List<Reason> reasons = jdbc.query("SELECT reason_id, tag_id, polarity, label_ko, label_en, generalize, "
                + "review_status, effect_tag_id, effect_direction, effect_scope FROM reason ORDER BY display_order",
                (rs, i) -> new Reason(rs.getString(1), rs.getString(2), Polarity.valueOf(rs.getString(3)),
                        rs.getString(4), rs.getString(5), rs.getBoolean(6), rs.getString(7), rs.getString(8),
                        EffectDirection.valueOf(rs.getString(9)), EffectScope.valueOf(rs.getString(10))));

        // ENUM은 정의 순서(POSITIVE, NEGATIVE)로 정렬된다 = TSV의 긍정 먼저
        List<ReasonOption> options = jdbc.query("SELECT m.canonical_key, o.polarity, o.display_order, o.reason_id, "
                + "o.review_status, o.label_ko_override, o.label_en_override, o.strict_eligible, o.veto_effect, "
                + "o.veto_label_ko, o.veto_label_en, o.strict_label_ko, o.strict_label_en, o.strict_target_tag, "
                + "o.priority_class, o.effect_tag_id, o.effect_direction, o.effect_scope "
                + "FROM menu_reason_option o JOIN menu m ON m.id = o.menu_id "
                + "WHERE m.catalog_order IS NOT NULL ORDER BY m.catalog_order, o.polarity, o.display_order",
                (rs, i) -> new ReasonOption(rs.getString(1), Polarity.valueOf(rs.getString(2)), rs.getInt(3),
                        rs.getString(4), rs.getString(5), rs.getString(6), rs.getString(7), rs.getBoolean(8),
                        VetoEffect.valueOf(rs.getString(9)), rs.getString(10), rs.getString(11), rs.getString(12),
                        rs.getString(13), rs.getString(14), PriorityClass.valueOf(rs.getString(15)), rs.getString(16),
                        EffectDirection.valueOf(rs.getString(17)), EffectScope.valueOf(rs.getString(18))));

        List<IndependentOption> independent = jdbc.query("SELECT m.canonical_key, o.option_id, o.label_ko, o.label_en, "
                + "o.allowed_opinions, o.requires_reason_id, o.effect_tag_id, o.effect_direction, o.scope, "
                + "o.default_checked, o.safety_verified FROM menu_independent_option o JOIN menu m ON m.id = o.menu_id "
                + "WHERE m.catalog_order IS NOT NULL ORDER BY m.catalog_order, o.option_id",
                (rs, i) -> {
                    Set<Opinion> allowed = EnumSet.noneOf(Opinion.class);
                    for (String s : rs.getString(5).split(",")) allowed.add(Opinion.valueOf(s));
                    return new IndependentOption(rs.getString(1), rs.getString(2), rs.getString(3), rs.getString(4),
                            Collections.unmodifiableSet(allowed), rs.getString(6), rs.getString(7), rs.getString(8),
                            rs.getString(9), rs.getBoolean(10), rs.getBoolean(11));
                });

        List<FeaturePolicy> policies = jdbc.query("SELECT m.canonical_key, p.spicy_operational, "
                + "p.crustacean_prompt_eligible, p.crustacean_recipe_variable, p.eating_effort_prompt_candidate, "
                + "p.allergy_safety_verified, p.odor_transfer_prompt_candidate, p.self_cooking_prompt_candidate "
                + "FROM menu_feature_policy p JOIN menu m ON m.id = p.menu_id "
                + "WHERE m.catalog_order IS NOT NULL ORDER BY m.catalog_order",
                (rs, i) -> new FeaturePolicy(rs.getString(1), rs.getBoolean(2), rs.getBoolean(3), rs.getBoolean(4),
                        rs.getBoolean(5), rs.getBoolean(6), rs.getBoolean(7), rs.getBoolean(8)));

        return new CatalogSnapshot(new CatalogSnapshot.Rows(versions.get(0), menus, families, aliases, expand, tags,
                features, relations, reasons, options, independent, policies));
    }

    private static Integer integer(ResultSet rs, int col) throws SQLException {
        int v = rs.getInt(col);
        return rs.wasNull() ? null : v;
    }

    private static Long longOrNull(ResultSet rs, int col) throws SQLException {
        long v = rs.getLong(col);
        return rs.wasNull() ? null : v;
    }
}
