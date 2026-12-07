package com.todaymeokkit.group;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.todaymeokkit.support.MySqlIntegrationTest;
import com.todaymeokkit.support.RequiresMySql;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

/**
 * Menu Data Builder가 넣은 확장 메뉴(source_ref 'mfds-nutri-std:*', default_position 없음)가
 * 기존 기능과 함께 동작하는지 (5-C 완료 조건): 대표 20개 시작 유지, 검색해서 목록에 추가, 방 후보 검색.
 */
@RequiresMySql
class BuilderCatalogTest extends MySqlIntegrationTest {

    @BeforeEach
    void builderRows() {
        // Builder --apply와 같은 형태의 행 (테스트 데이터)
        jdbc.update("INSERT INTO menu (canonical_key, name, category, allergen_status, allergen_tags, source_ref) "
                + "VALUES ('막창구이', '막창구이', 'KOREAN', 'UNKNOWN', JSON_ARRAY(), 'mfds-nutri-std:D308-378120000-0001')");
        jdbc.update("INSERT INTO menu (canonical_key, name, category, allergen_status, allergen_tags, source_ref) "
                + "VALUES ('김치볶음밥', '김치 볶음밥', 'KOREAN', 'UNKNOWN', JSON_ARRAY(), 'mfds-nutri-std:D1')");
        jdbc.update("INSERT INTO menu_alias (alias_key, menu_id) SELECT '김치 볶음밥', id FROM menu WHERE canonical_key = '김치볶음밥'");
    }

    @Test
    void newListsStillStartWithDefaultTwentyAndCanAddExtensionMenus() throws Exception {
        Browser owner = new Browser();
        signupAndLogin(owner, "owner1", "민지");
        JsonNode g = json(post(owner, "/api/groups", "{\"name\":\"동아리용\"}"));
        JsonNode detail = json(getAs(owner, "/api/groups/" + g.get("id").asText()));
        List<String> names = new ArrayList<>();
        detail.get("menus").forEach(m -> names.add(m.get("name").asText()));
        assertThat(names).hasSize(20).doesNotContain("막창구이").startsWith("떡볶이");

        JsonNode found = json(getAs(owner, "/api/menus?q=막창"));
        assertThat(found.get(0).get("name").asText()).isEqualTo("막창구이");
        List<String> ids = new ArrayList<>();
        detail.get("menus").forEach(m -> ids.add(m.get("menuId").asText()));
        ids.set(19, found.get(0).get("id").asText());
        mvc.perform(MockMvcRequestBuilders.put("/api/groups/" + g.get("id").asText() + "/menus").with(csrf())
                        .session(owner.session).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"menuIds\":[" + String.join(",", ids.stream().map(i -> "\"" + i + "\"").toList()) + "]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.menus[19].name").value("막창구이"));
    }

    @Test
    void roomsStartWithDefaultsAndFindExtensionMenusBySearch() throws Exception {
        Browser host = new Browser(), friend = new Browser();
        String code = createRoom(host, "민지");
        JsonNode room = json(getAs(host, "/api/rooms/" + code));
        assertThat(room.get("menus").size()).isEqualTo(20); // 방도 대표 20개로 시작
        join(friend, code, "준호");
        post(host, "/api/rooms/" + code + "/start", "{}").andExpect(status().isOk());

        JsonNode search = json(getAs(host, "/api/rooms/" + code + "/catalog?q=김치 볶음"));
        assertThat(search.get("items").get(0).get("name").asText()).isEqualTo("김치 볶음밥");
        assertThat(search.get("items").get(0).get("inRoom").asBoolean()).isFalse();
        assertThat(json(getAs(host, "/api/rooms/" + code + "/catalog?q=김치 볶음밥")).get("exactMatch").asBoolean()).isTrue();

        // 띄어 쓰든 붙여 쓰든 같은 확장 메뉴로 연결된다 (별칭)
        String phase = json(getAs(host, "/api/rooms/" + code)).get("phaseId").asText();
        post(host, "/api/rooms/" + code + "/phases/" + phase + "/ballots", "{\"menus\":[{\"customName\":\"김치볶음밥\"}]}")
                .andExpect(status().isCreated());
        post(friend, "/api/rooms/" + code + "/phases/" + phase + "/ballots", "{\"menus\":[{\"customName\":\"김치 볶음밥\"}]}")
                .andExpect(status().isCreated());
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM room_menu WHERE origin = 'CATALOG'", Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT name FROM room_menu WHERE origin = 'CATALOG'", String.class)).isEqualTo("김치 볶음밥");
    }
}
