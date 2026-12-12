package com.todaymeokkit.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.todaymeokkit.catalog.CatalogSnapshot.FeatureState;
import com.todaymeokkit.catalog.CatalogSnapshot.Menu;
import com.todaymeokkit.catalog.CatalogSnapshot.Polarity;
import com.todaymeokkit.domain.MenuCategory;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * 공통 규격의 데이터 계약 (docs/CONTRACT.md §1, §3). DB 없이 돈다.
 * 숫자는 FOOD_CATALOG v0.3.1 / integration_lab v0.5 검증 기록과 같아야 한다.
 */
class CatalogContractTest {
    static final CatalogSnapshot SNAPSHOT = TsvCatalogReader.fromClasspath("catalog");
    static final CatalogQuery CATALOG = new SnapshotCatalogQuery(SNAPSHOT);

    @Test
    void countsMatchCatalogRelease() {
        assertThat(SNAPSHOT.version()).isEqualTo("v0.3.1");
        assertThat(SNAPSHOT.menus()).hasSize(223);
        assertThat(SNAPSHOT.families()).hasSize(135);
        assertThat(SNAPSHOT.menus()).allMatch(Menu::active);
        assertThat(SNAPSHOT.menus().stream().filter(Menu::gridEligible)).hasSize(160);
        assertThat(SNAPSHOT.menus().stream().filter(m -> !m.gridEligible())).hasSize(63);
        assertThat(SNAPSHOT.tags()).hasSize(59);
        assertThat(SNAPSHOT.rows().features()).hasSize(223 * 59);
        assertThat(SNAPSHOT.reasons()).hasSize(49);
        assertThat(SNAPSHOT.rows().reasonOptions()).hasSize(851);
        assertThat(SNAPSHOT.rows().independentOptions()).hasSize(9);
        assertThat(SNAPSHOT.relations()).hasSize(21);
        assertThat(SNAPSHOT.countByCategory()).containsOnlyKeys(DisplayCategory.values());
    }

    @Test
    void canonicalKeysKeepExistingMenusAndNormalizeNewOnes() {
        // 기존 DB 메뉴 110개는 기존 canonical_key 그대로 (이름이 바뀐 6개 포함)
        assertThat(SNAPSHOT.menus().stream().filter(m -> m.legacyDbId() != null)).hasSize(110);
        assertThat(CATALOG.menu("돼지갈비구이")).get().extracting(Menu::nameKo).isEqualTo("돼지갈비");
        assertThat(CATALOG.menu("돼지갈비구이")).get().extracting(Menu::catalogKey).isNotNull();
        assertThat(CATALOG.menu("삼겹살")).get().extracting(Menu::legacyCategory).isEqualTo(MenuCategory.KOREAN);
        // 신규 113개는 이름을 MenuKeys로 정규화한 키
        assertThat(SNAPSHOT.menus().stream().filter(m -> m.legacyDbId() == null)).hasSize(113)
                .allMatch(m -> m.canonicalKey().equals(com.todaymeokkit.domain.MenuKeys.normalize(m.nameKo())));
        assertThat(SNAPSHOT.menuByCatalogKey("pork-belly-01")).get().extracting(Menu::canonicalKey).isEqualTo("삼겹살");
    }

    @Test
    void everyCategoryHasThreeFixedFamiliesAndAtMostTwelveGridFamilies() {
        for (DisplayCategory c : DisplayCategory.values()) {
            assertThat(CATALOG.fixedFamilies(c)).as(c.name()).hasSize(3);
            assertThat(CATALOG.gridFamilies(c)).as(c.name()).isNotEmpty();
            for (var f : CATALOG.gridFamilies(c)) {
                assertThat(CATALOG.gridVariants(f.familyKey())).allMatch(m -> m.variantWeight() > 0 && m.gridEligible());
            }
        }
        assertThat(CATALOG.fixedFamilies(DisplayCategory.KOREAN)).extracting(f -> f.nameKo())
                .containsExactlyInAnyOrder("삼겹살", "국밥", "김치찌개");
    }

    @Test
    void expandOptionsOnlyForTheSixExpandFamilies() {
        long expandFamilies = SNAPSHOT.families().stream().filter(f -> f.expandEnabled()).count();
        assertThat(expandFamilies).isEqualTo(6);
        int total = SNAPSHOT.families().stream().mapToInt(f -> CATALOG.expandOptions(f.familyKey()).size()).sum();
        assertThat(total).isEqualTo(17);
        assertThat(CATALOG.expandOptions("pork-belly")).isEmpty();
        assertThat(CATALOG.expandOptions("pasta")).hasSize(4);
    }

    @Test
    void searchUsesNamesAndAliasesIgnoringSpaces() {
        assertThat(CATALOG.resolve("돈까스")).get().extracting(Menu::nameKo).isEqualTo("돈가스");
        assertThat(CATALOG.resolve("닭가슴살샐러드")).get().extracting(Menu::nameKo).isEqualTo("닭가슴살 샐러드");
        assertThat(CATALOG.resolve("없는메뉴")).isEmpty();
        List<Menu> found = CATALOG.search("떡볶이", 10);
        assertThat(found).isNotEmpty();
        assertThat(found.get(0).nameKo()).isEqualTo("떡볶이"); // 정확히 일치가 먼저
        assertThat(CATALOG.search("  ", 5)).isEmpty();
    }

    @Test
    void featuresReasonsAndRelationsAreLinked() {
        assertThat(SNAPSHOT.ancestors("raw_fish")).containsExactlyInAnyOrder("fish", "raw", "seafood_all");
        assertThat(SNAPSHOT.ancestors("beef")).containsExactly("meat");
        assertThat(SNAPSHOT.state("삼겹살", "pork")).isIn(FeatureState.TYPICAL_PRESENT, FeatureState.DERIVED_PRESENT);
        assertThat(SNAPSHOT.features("삼겹살")).hasSize(59);
        var positive = SNAPSHOT.reasonOptions("삼겹살", Polarity.POSITIVE);
        assertThat(positive).isNotEmpty();
        assertThat(positive.get(0).reasonId()).isEqualTo("meat_positive");
        assertThat(positive).isSortedAccordingTo(java.util.Comparator.comparingInt(o -> o.displayOrder()));
        assertThat(SNAPSHOT.reasons().get("recent_negative").tagId()).isNull();
        assertThat(SNAPSHOT.policy("삼겹살")).isPresent();
        assertThat(SNAPSHOT.rows().independentOptions()).allMatch(o -> !o.safetyVerified()); // 안전 검증 전 배포 금지
    }

    @Test
    void repositoryDataFolderAndClasspathCopyAreTheSame() {
        // Gradle이 data/catalog를 복사한다. 별도 프로그램(Builder)은 디렉터리에서 직접 읽는다.
        CatalogSnapshot fromDir = TsvCatalogReader.fromDirectory(Path.of("..", "data", "catalog"));
        assertThat(fromDir.rows()).isEqualTo(SNAPSHOT.rows());
        // Python 참조 구현이 읽는 사본도 정본과 같아야 한다 (reference/README.md)
        Path lab = Path.of("..", "reference", "integration_lab_v0.5", "data");
        for (String name : List.of("feature_dictionary", "menu_features", "tag_relations", "reason_dictionary",
                "menu_reason_options", "menu_feature_policy", "menu_independent_options")) {
            assertThat(lab.resolve(name + ".tsv")).as(name).hasSameBinaryContentAs(Path.of("..", "data", "catalog", name + ".tsv"));
        }
        assertThat(lab.resolve("menu_catalog_source.tsv")).hasSameBinaryContentAs(Path.of("..", "data", "catalog", "menu_catalog.tsv"));
    }

    @Test
    void brokenReferencesAreRejected() {
        var r = SNAPSHOT.rows();
        var badMenu = new Menu("가짜", "fake-01", "no-such-family", "가짜", null, DisplayCategory.OTHER,
                MenuCategory.OTHER, null, true, true, true, false, null, 1, "x", "NEW_REVIEW", null, null,
                "PENDING", null, "PENDING_NEW");
        var menus = new java.util.ArrayList<>(r.menus());
        menus.add(badMenu);
        var broken = new CatalogSnapshot.Rows(r.version(), menus, r.families(), r.aliases(), r.expandCandidates(),
                r.tags(), r.features(), r.relations(), r.reasons(), r.reasonOptions(), r.independentOptions(), r.policies());
        assertThatThrownBy(() -> new CatalogSnapshot(broken)).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("family missing");
    }

    @Test
    void displayCategoryParsesTsvLabels() {
        assertThat(DisplayCategory.parse("치킨·버거")).isEqualTo(DisplayCategory.CHICKEN_BURGER);
        assertThat(DisplayCategory.parse("BUNSIK")).isEqualTo(DisplayCategory.BUNSIK);
        assertThat(Set.of(DisplayCategory.values())).hasSize(7);
        assertThatThrownBy(() -> DisplayCategory.parse("전체")).isInstanceOf(IllegalArgumentException.class);
    }
}
