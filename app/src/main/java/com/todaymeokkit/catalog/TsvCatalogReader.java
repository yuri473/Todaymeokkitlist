package com.todaymeokkit.catalog;

import com.todaymeokkit.catalog.CatalogSnapshot.*;
import com.todaymeokkit.domain.MenuCategory;
import com.todaymeokkit.domain.MenuKeys;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.function.Function;

/**
 * data/catalog/의 TSV 11개를 CatalogSnapshot으로 읽는다 (docs/CONTRACT.md §3).
 * 열은 이름으로 찾고, 필요한 열이 없으면 바로 실패한다. 빈 칸은 null, 0/1은 boolean.
 * 메뉴 키: 기존 메뉴는 existing_canonical_key, 신규 메뉴는 이름의 정규화 키(MenuKeys).
 * 앱에서는 Gradle이 data/catalog를 classpath의 catalog/로 복사하고(fromClasspath),
 * Menu Data Builder 같은 별도 프로그램은 디렉터리에서 바로 읽을 수 있다(fromDirectory).
 */
public final class TsvCatalogReader {
    public static final String VERSION = "v0.3.1";

    private final Function<String, InputStream> open;

    private TsvCatalogReader(Function<String, InputStream> open) { this.open = open; }

    public static CatalogSnapshot fromClasspath(String folder) {
        return new TsvCatalogReader(name -> {
            InputStream in = TsvCatalogReader.class.getResourceAsStream("/" + folder + "/" + name);
            if (in == null) throw new IllegalStateException("catalog file missing on classpath: " + folder + "/" + name);
            return in;
        }).read();
    }

    public static CatalogSnapshot fromDirectory(Path dir) {
        return new TsvCatalogReader(name -> {
            try {
                return Files.newInputStream(dir.resolve(name));
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }).read();
    }

    private CatalogSnapshot read() {
        List<Map<String, String>> catalog = table("menu_catalog.tsv");
        Map<String, String> keyOf = new HashMap<>(); // menu_key → canonical_key
        List<Menu> menus = new ArrayList<>();
        for (Map<String, String> r : catalog) {
            String existing = opt(r, "existing_canonical_key");
            String canonical = existing != null ? existing : MenuKeys.normalize(req(r, "name_ko"));
            keyOf.put(req(r, "menu_key"), canonical);
            String expandOrder = opt(r, "expand_order");
            String dbId = opt(r, "existing_db_id");
            menus.add(new Menu(canonical, req(r, "menu_key"), req(r, "family_id"), req(r, "name_ko"), opt(r, "name_en"),
                    DisplayCategory.parse(req(r, "display_category")),
                    MenuCategory.valueOf(req(r, "suggested_legacy_category")), opt(r, "original_category"),
                    bool(r, "active"), bool(r, "grid_eligible"), bool(r, "search_eligible"),
                    bool(r, "expand_eligible"), expandOrder == null ? null : Integer.valueOf(expandOrder),
                    Integer.parseInt(req(r, "variant_weight")), req(r, "exposure_group"),
                    req(r, "mapping_status"), dbId == null ? null : Long.valueOf(dbId), opt(r, "source_ref"),
                    req(r, "image_status"), opt(r, "image_note"), req(r, "feature_status")));
        }
        Function<Map<String, String>, String> menuKey = r -> {
            String canonical = keyOf.get(req(r, "menu_key"));
            if (canonical == null) throw new IllegalStateException("catalog: unknown menu_key " + r.get("menu_key"));
            return canonical;
        };

        List<Family> families = table("menu_families.tsv").stream().map(r -> new Family(
                req(r, "family_id"), req(r, "family_name_ko"), DisplayCategory.parse(req(r, "display_category")),
                req(r, "selection_type"), bool(r, "is_fixed"), req(r, "exposure_group"),
                bool(r, "grid_available"), bool(r, "expand_enabled"))).toList();

        List<Alias> aliases = table("menu_alias_suggestions.tsv").stream()
                .map(r -> new Alias(req(r, "alias"), menuKey.apply(r), req(r, "status"))).toList();

        List<ExpandCandidate> expand = table("expand_candidates.tsv").stream()
                .map(r -> new ExpandCandidate(req(r, "family_id"), menuKey.apply(r),
                        Integer.parseInt(req(r, "display_order")))).toList();

        List<FeatureTag> tags = table("feature_dictionary.tsv").stream().map(r -> new FeatureTag(
                req(r, "tag_id"), req(r, "category"), req(r, "name_ko"), req(r, "name_en"), req(r, "kind"),
                req(r, "review_status"), bool(r, "strict_avoidance_enabled"),
                opt(r, "strict_label_ko"), opt(r, "strict_label_en"))).toList();

        List<MenuFeature> features = table("menu_features.tsv").stream().map(r -> new MenuFeature(
                menuKey.apply(r), req(r, "tag_id"), FeatureState.valueOf(req(r, "state")),
                req(r, "basis"), req(r, "review_status"))).toList();

        List<TagRelation> relations = table("tag_relations.tsv").stream().map(r -> new TagRelation(
                req(r, "from_tag"), req(r, "to_tag"), TagRelationType.valueOf(req(r, "relation")),
                req(r, "rule"))).toList();

        List<Reason> reasons = table("reason_dictionary.tsv").stream().map(r -> new Reason(
                req(r, "reason_id"), opt(r, "tag_id"), polarity(r), req(r, "label_ko"), req(r, "label_en"),
                bool(r, "generalize"), req(r, "review_status"), opt(r, "effect_tag_id"),
                EffectDirection.valueOf(req(r, "effect_direction")),
                EffectScope.valueOf(req(r, "effect_scope")))).toList();

        List<ReasonOption> options = table("menu_reason_options.tsv").stream().map(r -> new ReasonOption(
                menuKey.apply(r), polarity(r), Integer.parseInt(req(r, "display_order")), req(r, "reason_id"),
                req(r, "review_status"), opt(r, "label_ko_override"), opt(r, "label_en_override"),
                bool(r, "strict_eligible"), VetoEffect.valueOf(req(r, "veto_effect")),
                opt(r, "veto_label_ko"), opt(r, "veto_label_en"), opt(r, "strict_label_ko"), opt(r, "strict_label_en"),
                opt(r, "strict_target_tag"), PriorityClass.valueOf(req(r, "priority_class")),
                opt(r, "effect_tag_id"), EffectDirection.valueOf(req(r, "effect_direction")),
                EffectScope.valueOf(req(r, "effect_scope")))).toList();

        List<IndependentOption> independent = table("menu_independent_options.tsv").stream().map(r -> {
            Set<Opinion> allowed = EnumSet.noneOf(Opinion.class);
            for (String s : req(r, "allowed_opinions").split(" ")) allowed.add(Opinion.valueOf(s));
            return new IndependentOption(menuKey.apply(r), req(r, "option_id"), req(r, "label_ko"),
                    req(r, "label_en"), Collections.unmodifiableSet(allowed), opt(r, "requires_reason_id"),
                    req(r, "effect_tag_id"), req(r, "effect_direction"), req(r, "scope"),
                    bool(r, "default_checked"), bool(r, "safety_verified"));
        }).toList();

        List<FeaturePolicy> policies = table("menu_feature_policy.tsv").stream().map(r -> new FeaturePolicy(
                menuKey.apply(r), bool(r, "spicy_operational"), bool(r, "crustacean_prompt_eligible"),
                bool(r, "crustacean_recipe_variable"), bool(r, "eating_effort_prompt_candidate"),
                bool(r, "allergy_safety_verified"), bool(r, "odor_transfer_prompt_candidate"),
                bool(r, "self_cooking_prompt_candidate"))).toList();

        return new CatalogSnapshot(new CatalogSnapshot.Rows(VERSION, menus, families, aliases, expand, tags,
                features, relations, reasons, options, independent, policies));
    }

    private List<Map<String, String>> table(String name) {
        try (InputStream in = open.apply(name);
             BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String header = reader.readLine();
            if (header == null) throw new IllegalStateException("catalog: empty file " + name);
            String[] columns = stripBom(header).split("\t", -1);
            List<Map<String, String>> rows = new ArrayList<>();
            String line;
            int lineNo = 1;
            while ((line = reader.readLine()) != null) {
                lineNo++;
                if (line.isEmpty()) continue;
                String[] cells = line.split("\t", -1);
                if (cells.length != columns.length) {
                    throw new IllegalStateException("catalog: " + name + ":" + lineNo + " has " + cells.length
                            + " cells, header has " + columns.length);
                }
                Map<String, String> row = new HashMap<>();
                for (int i = 0; i < columns.length; i++) row.put(columns[i], cells[i]);
                row.put("#file", name + ":" + lineNo);
                rows.add(row);
            }
            return rows;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static String stripBom(String s) { return s.startsWith("﻿") ? s.substring(1) : s; }

    private static String req(Map<String, String> r, String column) {
        String v = opt(r, column);
        if (v == null) throw new IllegalStateException("catalog: " + r.get("#file") + " missing " + column);
        return v;
    }

    private static String opt(Map<String, String> r, String column) {
        if (!r.containsKey(column)) throw new IllegalStateException("catalog: " + r.get("#file") + " has no column " + column);
        String v = r.get(column);
        return v == null || v.isEmpty() ? null : v;
    }

    private static boolean bool(Map<String, String> r, String column) {
        return switch (req(r, column)) {
            case "1" -> true;
            case "0" -> false;
            default -> throw new IllegalStateException("catalog: " + r.get("#file") + " " + column + " is not 0/1");
        };
    }

    private static Polarity polarity(Map<String, String> r) {
        return Polarity.valueOf(req(r, "polarity").toUpperCase(Locale.ROOT));
    }
}
