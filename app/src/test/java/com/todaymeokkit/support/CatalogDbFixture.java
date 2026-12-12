package com.todaymeokkit.support;

import com.todaymeokkit.catalog.CatalogSnapshot;
import com.todaymeokkit.catalog.CatalogSnapshot.*;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * 테스트 DB에 카탈로그 전체를 V4 테이블로 넣는다 (docs/CONTRACT.md §2).
 * 실제 반영은 Menu Data Builder의 catalog 명령이 맡고, 이 클래스는 스키마 적합성 검사와
 * DB에 카탈로그가 있어야 하는 통합 테스트용이다. 정리는 MySqlIntegrationTest.cleanCatalogTables().
 * 기존 메뉴(canonical_key 일치)는 UPDATE, 없는 메뉴는 source_ref 'catalog:<버전>:<menu_key>'로 INSERT.
 */
public final class CatalogDbFixture {
    private CatalogDbFixture() {}

    /** 넣은 뒤 canonical_key → menu.id 를 돌려준다. */
    public static Map<String, Long> load(JdbcTemplate jdbc, CatalogSnapshot s) {
        jdbc.batchUpdate("INSERT INTO menu_family (family_key, name_ko, display_category, selection_type, is_fixed, "
                        + "exposure_group, grid_available, expand_enabled) VALUES (?,?,?,?,?,?,?,?)",
                s.families().stream().map(f -> new Object[]{f.familyKey(), f.nameKo(), f.displayCategory().name(),
                        f.selectionType(), f.fixed(), f.exposureGroup(), f.gridAvailable(), f.expandEnabled()}).toList());

        Map<String, Long> ids = new HashMap<>();
        for (Menu m : s.menus()) {
            List<Long> found = jdbc.queryForList("SELECT id FROM menu WHERE canonical_key = ?", Long.class, m.canonicalKey());
            if (found.isEmpty()) {
                jdbc.update("INSERT INTO menu (canonical_key, name, name_en, category, allergen_status, allergen_tags, source_ref) "
                                + "VALUES (?,?,?,?, 'UNKNOWN', JSON_ARRAY(), ?)",
                        m.canonicalKey(), m.nameKo(), m.nameEn(), m.legacyCategory().name(),
                        "catalog:" + s.version() + ":" + m.catalogKey());
                found = jdbc.queryForList("SELECT id FROM menu WHERE canonical_key = ?", Long.class, m.canonicalKey());
            }
            long id = found.get(0);
            ids.put(m.canonicalKey(), id);
            jdbc.update("UPDATE menu SET catalog_key=?, family_key=?, display_category=?, active=?, grid_eligible=?, "
                            + "search_eligible=?, expand_eligible=?, expand_order=?, variant_weight=?, exposure_group=?, "
                            + "mapping_status=?, original_category=?, image_status=?, image_note=?, feature_status=?, "
                            + "catalog_version=? WHERE id=?",
                    m.catalogKey(), m.familyKey(), m.displayCategory().name(), m.active(), m.gridEligible(),
                    m.searchEligible(), m.expandEligible(), m.expandOrder(), m.variantWeight(), m.exposureGroup(),
                    m.mappingStatus(), m.originalCategory(), m.imageStatus(), m.imageNote(), m.featureStatus(),
                    s.version(), id);
        }

        for (Alias a : s.aliases()) {
            jdbc.update("INSERT INTO menu_alias (alias_key, menu_id, catalog_status) VALUES (?,?,?) "
                            + "ON DUPLICATE KEY UPDATE alias_key = alias_key", // 기존 별칭(시드)은 그대로 둔다
                    com.todaymeokkit.domain.MenuKeys.normalize(a.alias()), ids.get(a.canonicalKey()), a.status());
        }

        jdbc.batchUpdate("INSERT INTO feature_tag VALUES (?,?,?,?,?,?,?,?,?)", s.tags().values().stream()
                .map(t -> new Object[]{t.tagId(), t.category(), t.nameKo(), t.nameEn(), t.kind(), t.reviewStatus(),
                        t.strictAvoidanceEnabled(), t.strictLabelKo(), t.strictLabelEn()}).toList());
        jdbc.batchUpdate("INSERT INTO tag_relation VALUES (?,?,?,?)", s.relations().stream()
                .map(r -> new Object[]{r.fromTag(), r.toTag(), r.relation().name(), r.rule()}).toList());

        List<Object[]> features = new ArrayList<>();
        for (MenuFeature f : s.rows().features()) {
            features.add(new Object[]{ids.get(f.canonicalKey()), f.tagId(), f.state().name(), f.basis(), f.reviewStatus()});
        }
        jdbc.batchUpdate("INSERT INTO menu_feature VALUES (?,?,?,?,?)", features);

        jdbc.batchUpdate("INSERT INTO menu_feature_policy VALUES (?,?,?,?,?,?,?,?)", s.rows().policies().stream()
                .map(p -> new Object[]{ids.get(p.canonicalKey()), p.spicyOperational(), p.crustaceanPromptEligible(),
                        p.crustaceanRecipeVariable(), p.eatingEffortPromptCandidate(), p.allergySafetyVerified(),
                        p.odorTransferPromptCandidate(), p.selfCookingPromptCandidate()}).toList());

        jdbc.batchUpdate("INSERT INTO reason VALUES (?,?,?,?,?,?,?,?,?,?)", s.reasons().values().stream()
                .map(r -> new Object[]{r.reasonId(), r.tagId(), r.polarity().name(), r.labelKo(), r.labelEn(),
                        r.generalize(), r.reviewStatus(), r.effectTagId(), r.effectDirection().name(),
                        r.effectScope().name()}).toList());

        jdbc.batchUpdate("INSERT INTO menu_reason_option VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                s.rows().reasonOptions().stream().map(o -> new Object[]{ids.get(o.canonicalKey()), o.polarity().name(),
                        o.reasonId(), o.displayOrder(), o.reviewStatus(), o.labelKoOverride(), o.labelEnOverride(),
                        o.strictEligible(), o.vetoEffect().name(), o.vetoLabelKo(), o.vetoLabelEn(), o.strictLabelKo(),
                        o.strictLabelEn(), o.strictTargetTag(), o.priorityClass().name(), o.effectTagId(),
                        o.effectDirection().name(), o.effectScope().name()}).toList());

        jdbc.batchUpdate("INSERT INTO menu_independent_option VALUES (?,?,?,?,?,?,?,?,?,?,?)",
                s.rows().independentOptions().stream().map(o -> new Object[]{ids.get(o.canonicalKey()), o.optionId(),
                        o.labelKo(), o.labelEn(),
                        o.allowedOpinions().stream().map(Enum::name).sorted().collect(Collectors.joining(",")),
                        o.requiresReasonId(), o.effectTagId(), o.effectDirection(), o.scope(), o.defaultChecked(),
                        o.safetyVerified()}).toList());
        return ids;
    }
}
