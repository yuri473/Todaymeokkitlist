package com.todaymeokkit.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.todaymeokkit.builder.CatalogApplier;
import com.todaymeokkit.support.MySqlIntegrationTest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration;
import org.springframework.boot.autoconfigure.jdbc.JdbcTemplateAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

/**
 * 운영 구현(app.catalog.source=db): Menu Data Builder catalog --apply로 테스트 DB를 채우고
 * DB에서 읽은 카탈로그가 공통 계약(CatalogQueryContract)을 통과하는지, 반영이 멱등이고 기존 데이터를 지우지 않는지 확인한다.
 */
class JdbcCatalogQueryTest extends MySqlIntegrationTest {

    /** 반영 → DB에서 읽기 → 정리를 한 번 하고, 읽은 스냅숏으로 계약 테스트 6개를 돌린다. */
    private static CatalogSnapshot fromDb;

    @AfterEach
    void cleanUp() { cleanCatalogTables(); }

    @Nested
    class Contract extends CatalogQueryContract {
        @Override
        protected CatalogQuery catalog() {
            synchronized (JdbcCatalogQueryTest.class) {
                if (fromDb == null) {
                    applyCatalog();
                    fromDb = JdbcCatalogReader.read(jdbc);
                }
            }
            return new SnapshotCatalogQuery(fromDb);
        }
    }

    @Test
    void secondApplyChangesNothing() {
        CatalogApplier.Summary first = applyCatalog();
        assertThat(first.menusInserted() + first.menusUpdated()).isEqualTo(223);
        assertThat(first.familiesInserted()).isEqualTo(135);
        assertThat(first.derivedReplaced()).isTrue();
        String before = fingerprint();

        CatalogApplier.Summary second = applyCatalog();
        assertThat(second.nothingChanged()).isTrue();
        assertThat(second.menusUnchanged()).isEqualTo(223);
        assertThat(second.aliasesUnchanged()).isEqualTo(31);
        assertThat(fingerprint()).isEqualTo(before);
    }

    @Test
    void inactivatesOnlyDataMenusAndDeletesNothing() {
        // 공공데이터 Builder가 넣은 카탈로그 밖 메뉴, 사용자가 그룹에 추가한 메뉴
        jdbc.update("INSERT INTO menu (canonical_key, name, category, allergen_tags, source_ref) "
                + "VALUES ('테스트공공메뉴', '테스트공공메뉴', 'OTHER', JSON_ARRAY(), 'mfds-nutri-std:T1')");
        jdbc.update("INSERT INTO menu (canonical_key, name, category, allergen_tags, source_ref) "
                + "VALUES ('테스트그룹메뉴', '테스트그룹메뉴', 'OTHER', JSON_ARRAY(), 'group:1')");
        long menusBefore = count("SELECT COUNT(*) FROM menu");
        long aliasesBefore = count("SELECT COUNT(*) FROM menu_alias");
        try {
            CatalogApplier.Summary s = applyCatalog();
            assertThat(s.menusInactivated()).isEqualTo(1);
            assertThat(s.otherMenusUntouched()).isEqualTo(1);
            assertThat(active("테스트공공메뉴")).isFalse();
            assertThat(active("테스트그룹메뉴")).isTrue();
            assertThat(count("SELECT COUNT(*) FROM menu")).isEqualTo(menusBefore + s.menusInserted());
            assertThat(count("SELECT COUNT(*) FROM menu_alias")).isEqualTo(aliasesBefore + s.aliasesInserted());
            // 대표 메뉴 20개는 모두 카탈로그에 있어 같은 행을 쓴다
            assertThat(count("SELECT COUNT(*) FROM menu WHERE default_position IS NOT NULL AND catalog_order IS NOT NULL"))
                    .isEqualTo(20);
            assertThat(jdbc.queryForObject("SELECT name FROM menu WHERE canonical_key = '돼지갈비구이'", String.class))
                    .isEqualTo("돼지갈비");
            assertThat(jdbc.queryForObject("SELECT source_ref FROM menu WHERE canonical_key = '돼지갈비구이'", String.class))
                    .startsWith("catalog:v0.3.1:");
        } finally {
            cleanCatalogTables();
            jdbc.update("DELETE FROM menu WHERE canonical_key IN ('테스트공공메뉴', '테스트그룹메뉴')");
        }
    }

    @Test
    void conflictingAliasRollsBackEverything() {
        // 카탈로그 별칭 '자장면'(→ 짜장면)이 이미 다른 메뉴를 가리키면 중단하고 아무것도 바꾸지 않는다
        jdbc.update("INSERT INTO menu_alias (alias_key, menu_id) SELECT '자장면', id FROM menu WHERE canonical_key = '짬뽕'");
        try {
            String before = fingerprint();
            assertThatThrownBy(this::applyCatalog).hasRootCauseInstanceOf(CatalogApplier.ConflictException.class)
                    .rootCause().hasMessageContaining("자장면");
            assertThat(fingerprint()).isEqualTo(before);
            assertThat(count("SELECT COUNT(*) FROM menu_family")).isZero();
            assertThat(count("SELECT COUNT(*) FROM menu WHERE source_ref LIKE 'catalog:%'")).isZero();
        } finally {
            jdbc.update("DELETE FROM menu_alias WHERE alias_key = '자장면'");
        }
    }

    @Test
    void dbSourceRefusesToStartWithoutCatalog() {
        new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(DataSourceAutoConfiguration.class, JdbcTemplateAutoConfiguration.class))
                .withUserConfiguration(CatalogConfig.class)
                .withPropertyValues("app.catalog.source=db", "spring.datasource.url=" + System.getenv("TEST_DB_URL"),
                        "spring.datasource.username=" + System.getenv().getOrDefault("TEST_DB_USERNAME", "menu_app"),
                        "spring.datasource.password=" + System.getenv().getOrDefault("TEST_DB_PASSWORD", ""))
                .run(ctx -> assertThat(ctx).hasFailed().getFailure().rootCause().hasMessageContaining("catalog --apply"));
    }

    private String fingerprint() {
        return String.join("\n", jdbc.queryForList("SELECT CONCAT_WS('|', id, canonical_key, name, IFNULL(name_en,''), category, "
                + "source_ref, active, IFNULL(catalog_key,''), IFNULL(catalog_order,'')) FROM menu ORDER BY id", String.class))
                + String.join("\n", jdbc.queryForList("SELECT CONCAT_WS('|', alias_key, menu_id, IFNULL(catalog_status,'')) "
                + "FROM menu_alias ORDER BY alias_key", String.class))
                + count("SELECT COUNT(*) FROM menu_feature") + "/" + count("SELECT COUNT(*) FROM menu_reason_option");
    }

    private boolean active(String key) {
        return Boolean.TRUE.equals(jdbc.queryForObject("SELECT active FROM menu WHERE canonical_key = ?", Boolean.class, key));
    }

    private long count(String sql) {
        return jdbc.queryForObject(sql, Long.class);
    }
}
