package com.todaymeokkit.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.todaymeokkit.support.MySqlIntegrationTest;
import com.todaymeokkit.support.RequiresMySql;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;

/**
 * V4·V5 스키마가 카탈로그·특징·이유 데이터를 손실 없이 담는지 실제 MySQL에서 확인한다 (docs/CONTRACT.md §2).
 * 데이터는 운영과 같은 Menu Data Builder catalog 명령으로 넣는다.
 * 앱 컨텍스트가 뜨면 Hibernate validate도 통과한 것이다.
 */
@RequiresMySql
class CatalogSchemaTest extends MySqlIntegrationTest {
    @Autowired CatalogQuery catalog;

    /** 방 그리드(room_menu)가 이 테스트가 넣은 카탈로그 메뉴를 참조하므로 방 데이터부터 지운다. */
    @AfterEach
    void cleanUp() { cleanDatabase(); }

    @Test
    void wholeCatalogFitsTheSchema() {
        CatalogSnapshot s = catalog.snapshot();
        applyCatalog();
        Map<String, Long> ids = catalogIds();

        assertThat(ids).hasSize(223);
        assertThat(count("SELECT COUNT(*) FROM menu WHERE catalog_key IS NOT NULL")).isEqualTo(223);
        assertThat(count("SELECT COUNT(*) FROM menu_family")).isEqualTo(135);
        assertThat(count("SELECT COUNT(*) FROM feature_tag")).isEqualTo(59);
        assertThat(count("SELECT COUNT(*) FROM menu_feature")).isEqualTo(223 * 59);
        assertThat(count("SELECT COUNT(*) FROM reason")).isEqualTo(49);
        assertThat(count("SELECT COUNT(*) FROM menu_reason_option")).isEqualTo(851);
        assertThat(count("SELECT COUNT(*) FROM menu_independent_option")).isEqualTo(9);
        assertThat(count("SELECT COUNT(*) FROM menu_feature_policy")).isEqualTo(223);
        assertThat(count("SELECT COUNT(*) FROM tag_relation")).isEqualTo(21);

        // 기본 메뉴 20개 중 카탈로그에 있는 메뉴는 같은 행을 쓴다 (새 행을 만들지 않음)
        assertThat(count("SELECT COUNT(*) FROM menu WHERE default_position IS NOT NULL AND catalog_key IS NOT NULL"))
                .isPositive();
        assertThat(jdbc.queryForObject("SELECT catalog_key FROM menu WHERE canonical_key = '삼겹살'", String.class))
                .isEqualTo("pork-belly-01");

        // 긴 근거 문장, 빈 값(NULL), SET 값이 그대로 남는다
        var longest = s.rows().features().stream().max((a, b) -> a.basis().length() - b.basis().length()).orElseThrow();
        assertThat(jdbc.queryForObject("SELECT basis FROM menu_feature WHERE menu_id = ? AND tag_id = ?", String.class,
                ids.get(longest.canonicalKey()), longest.tagId())).isEqualTo(longest.basis());
        assertThat(count("SELECT COUNT(*) FROM reason WHERE tag_id IS NULL")).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT allowed_opinions FROM menu_independent_option LIMIT 1", String.class))
                .isEqualTo("GENERAL_DISLIKE,ABSOLUTE_EXCLUDE");
        assertThat(count("SELECT COUNT(*) FROM menu_reason_option WHERE label_ko_override IS NULL"))
                .isEqualTo(s.rows().reasonOptions().stream().filter(o -> o.labelKoOverride() == null).count());
    }

    @Test
    void roomGridAcceptsTwelvePerCategoryAndOneMenuPerFamily() throws Exception {
        applyCatalog();
        Map<String, Long> ids = catalogIds();
        String code = createRoom(new Browser(), "민지");
        long room = jdbc.queryForObject("SELECT id FROM battle_room WHERE code = ?", Long.class, code);
        String insert = "INSERT INTO room_grid_item VALUES (?,?,?,?,?,?)";
        jdbc.update(insert, room, "KOREAN", 1, "pork-belly", ids.get("삼겹살"), true);
        assertThatThrownBy(() -> jdbc.update(insert, room, "KOREAN", 13, "gukbap", ids.get("삼겹살"), false))
                .isInstanceOf(DataAccessException.class).hasMessageContaining("room_grid_item_chk"); // 한 탭에 최대 12개
        assertThatThrownBy(() -> jdbc.update(insert, room, "KOREAN", 2, "pork-belly", ids.get("삼겹살"), false))
                .isInstanceOf(DataIntegrityViolationException.class); // 같은 방에 같은 계열 한 번
    }

    private Map<String, Long> catalogIds() {
        Map<String, Long> ids = new HashMap<>();
        jdbc.query("SELECT canonical_key, id FROM menu WHERE catalog_order IS NOT NULL",
                (org.springframework.jdbc.core.RowCallbackHandler) rs -> ids.put(rs.getString(1), rs.getLong(2)));
        return ids;
    }

    private long count(String sql) {
        return jdbc.queryForObject(sql, Long.class);
    }
}
