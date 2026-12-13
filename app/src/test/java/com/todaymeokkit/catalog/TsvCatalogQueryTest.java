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
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

/**
 * TSV 구현(개발·테스트용 가짜 구현)이 공통 계약을 통과하는지 + TSV 읽기 고유 검사 (docs/CONTRACT.md §3.4). DB 없이 돈다.
 */
class TsvCatalogQueryTest extends CatalogQueryContract {
    static final CatalogSnapshot SNAPSHOT = TsvCatalogReader.fromClasspath("catalog");
    static final CatalogQuery CATALOG = new SnapshotCatalogQuery(SNAPSHOT);

    @Override
    protected CatalogQuery catalog() { return CATALOG; }

    @Test
    void fakeImplementationIsRegisteredOnlyWhenExplicitlyEnabled() {
        var runner = new ApplicationContextRunner().withUserConfiguration(CatalogConfig.class);
        runner.run(ctx -> assertThat(ctx).doesNotHaveBean(CatalogQuery.class));                // 기본값: 등록 안 함
        runner.withPropertyValues("app.catalog.source=db")                                   // 운영: TSV가 아니라 DB 구현
                .run(ctx -> assertThat(ctx).hasFailed().getFailure().hasMessageContaining("dbCatalogQuery")); // (여기엔 DB 없음)
        runner.withPropertyValues("app.catalog.source=tsv")
                .run(ctx -> assertThat(ctx).hasSingleBean(CatalogQuery.class));                // 개발·테스트만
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
