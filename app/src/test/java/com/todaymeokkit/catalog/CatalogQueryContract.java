package com.todaymeokkit.catalog;

import static org.assertj.core.api.Assertions.assertThat;

import com.todaymeokkit.catalog.CatalogQuery.GridFamily;
import com.todaymeokkit.catalog.CatalogSnapshot.Family;
import com.todaymeokkit.catalog.CatalogSnapshot.FeatureState;
import com.todaymeokkit.catalog.CatalogSnapshot.Menu;
import com.todaymeokkit.catalog.CatalogSnapshot.Polarity;
import com.todaymeokkit.domain.MenuCategory;
import com.todaymeokkit.domain.MenuKeys;
import java.util.Comparator;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * CatalogQuery 공통 계약 (docs/CONTRACT.md §3.4). 모든 구현(TSV, DB)이 이 클래스를 상속해 통과해야 한다.
 * 숫자는 FOOD_CATALOG v0.3.1 / integration_lab v0.5 검증 기록과 같다.
 */
public abstract class CatalogQueryContract {

    /** 검사할 구현. DB 구현은 Builder로 반영한 DB를 읽는 인스턴스를 돌려준다. */
    protected abstract CatalogQuery catalog();

    /** 비교 기준이 되는 정본(TSV) 사본. */
    protected static final CatalogSnapshot REFERENCE = TsvCatalogReader.fromClasspath("catalog");

    @Test
    void holdsTheWholeCatalogWithoutLoss() {
        // 손실 없음: 모든 행·열이 정본 TSV와 같다
        assertThat(catalog().snapshot().rows()).isEqualTo(REFERENCE.rows());
        CatalogSnapshot s = catalog().snapshot();
        assertThat(s.version()).isEqualTo("v0.3.1");
        assertThat(s.menus()).hasSize(223);
        assertThat(s.families()).hasSize(135);
        assertThat(s.menus().stream().filter(Menu::gridEligible)).hasSize(160);
        assertThat(s.menus().stream().filter(m -> !m.gridEligible())).hasSize(63);
        assertThat(s.tags()).hasSize(59);
        assertThat(s.rows().features()).hasSize(223 * 59);
        assertThat(s.reasons()).hasSize(49);
        assertThat(s.rows().reasonOptions()).hasSize(851);
        assertThat(s.rows().independentOptions()).hasSize(9);
        assertThat(s.relations()).hasSize(21);
        assertThat(s.aliases()).hasSize(31);
        assertThat(s.countByCategory()).containsOnlyKeys(DisplayCategory.values());
        assertThat(catalog().activeMenus()).hasSize(223);
    }

    @Test
    void canonicalKeysKeepExistingMenusAndNormalizeNewOnes() {
        CatalogSnapshot s = catalog().snapshot();
        assertThat(s.menus().stream().filter(m -> m.legacyDbId() != null)).hasSize(110);
        assertThat(catalog().menu("돼지갈비구이")).get().extracting(Menu::nameKo).isEqualTo("돼지갈비");
        assertThat(catalog().menu("삼겹살")).get().extracting(Menu::legacyCategory).isEqualTo(MenuCategory.KOREAN);
        assertThat(s.menus().stream().filter(m -> m.legacyDbId() == null)).hasSize(113)
                .allMatch(m -> m.canonicalKey().equals(MenuKeys.normalize(m.nameKo())));
        assertThat(s.menuByCatalogKey("pork-belly-01")).get().extracting(Menu::canonicalKey).isEqualTo("삼겹살");
        assertThat(catalog().selectable("삼겹살")).isTrue();
        assertThat(catalog().selectable("카탈로그에없는메뉴")).isFalse();
    }

    @Test
    void gridCandidatesKeepEveryVariantForWeightedDraw() {
        for (DisplayCategory c : DisplayCategory.values()) {
            List<GridFamily> grid = catalog().gridCandidates(c);
            assertThat(grid.subList(0, 3)).as(c.name()).allMatch(g -> g.family().fixed()); // 고정 3개가 먼저
            assertThat(grid.stream().filter(g -> g.family().fixed())).as(c.name()).hasSize(3);
            assertThat(grid).allMatch(g -> !g.variants().isEmpty()
                    && g.variants().stream().allMatch(m -> m.gridEligible() && m.variantWeight() > 0
                    && m.familyKey().equals(g.family().familyKey())));
        }
        // 계열당 하나로 줄이지 않는다: 치킨 계열은 세부 메뉴 여러 개와 가중치를 준다
        GridFamily chicken = catalog().gridCandidates(DisplayCategory.CHICKEN_BURGER).stream()
                .filter(g -> g.family().familyKey().equals("chicken")).findFirst().orElseThrow();
        assertThat(chicken.variants().size()).isGreaterThan(1);
        assertThat(catalog().fixedFamilies(DisplayCategory.KOREAN)).extracting(Family::nameKo)
                .containsExactlyInAnyOrder("삼겹살", "국밥", "김치찌개");
        // 유형 균형·노출 그룹 상한에 필요한 메타데이터
        assertThat(chicken.family().selectionType()).isNotBlank();
        assertThat(chicken.family().exposureGroup()).isNotBlank();
    }

    @Test
    void expandOptionsOnlyForTheSixExpandFamilies() {
        CatalogSnapshot s = catalog().snapshot();
        assertThat(s.families().stream().filter(Family::expandEnabled)).hasSize(6);
        assertThat(s.families().stream().mapToInt(f -> catalog().expandOptions(f.familyKey()).size()).sum()).isEqualTo(17);
        assertThat(catalog().expandOptions("pork-belly")).isEmpty();
        assertThat(catalog().expandOptions("pasta")).hasSize(4);
    }

    @Test
    void searchUsesNamesAndAliasesIgnoringSpaces() {
        assertThat(catalog().resolve("돈까스")).get().extracting(Menu::nameKo).isEqualTo("돈가스");
        assertThat(catalog().resolve("닭가슴살샐러드")).get().extracting(Menu::nameKo).isEqualTo("닭가슴살 샐러드");
        assertThat(catalog().resolve("없는메뉴")).isEmpty();
        List<Menu> found = catalog().search("떡볶이", 10);
        assertThat(found).isNotEmpty();
        assertThat(found.get(0).nameKo()).isEqualTo("떡볶이"); // 정확히 일치가 먼저
        assertThat(catalog().search("  ", 5)).isEmpty();
    }

    @Test
    void featuresReasonsPoliciesAndRelationsAreLinked() {
        CatalogSnapshot s = catalog().snapshot();
        assertThat(s.ancestors("raw_fish")).containsExactlyInAnyOrder("fish", "raw", "seafood_all");
        assertThat(s.ancestors("beef")).containsExactly("meat");
        assertThat(s.state("삼겹살", "pork")).isIn(FeatureState.TYPICAL_PRESENT, FeatureState.DERIVED_PRESENT);
        assertThat(s.features("삼겹살")).hasSize(59);
        var positive = s.reasonOptions("삼겹살", Polarity.POSITIVE);
        assertThat(positive.get(0).reasonId()).isEqualTo("meat_positive");
        assertThat(positive).isSortedAccordingTo(Comparator.comparingInt(o -> o.displayOrder()));
        assertThat(s.reasons().get("recent_negative").tagId()).isNull();
        assertThat(s.policy("삼겹살")).isPresent();
        assertThat(s.rows().independentOptions()).allMatch(o -> !o.safetyVerified()); // 안전 검증 전 배포 금지
    }
}
