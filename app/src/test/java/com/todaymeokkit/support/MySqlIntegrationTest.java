package com.todaymeokkit.support;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.todaymeokkit.service.GuestService;
import jakarta.servlet.http.Cookie;
import java.time.Instant;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/**
 * 실제 MySQL(격리된 테스트 DB)에서 도는 통합 테스트 기반 (명세 §12).
 * TEST_DB_URL, TEST_DB_USERNAME, TEST_DB_PASSWORD 환경변수가 있을 때만 실행된다.
 * 예) TEST_DB_URL=jdbc:mysql://localhost:3306/menu_battle_test
 */
@SpringBootTest
@AutoConfigureMockMvc
@RequiresMySql
@Import(MySqlIntegrationTest.ClockConfig.class)
public abstract class MySqlIntegrationTest {
    public static final Instant T0 = Instant.parse("2026-12-01T03:00:00Z");

    @TestConfiguration
    static class ClockConfig {
        @Bean
        @Primary
        MutableClock testClock() { return new MutableClock(T0); }

        @Bean
        @Primary
        ScriptedRandom testRandom() { return new ScriptedRandom(); }
    }

    @DynamicPropertySource
    static void datasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> System.getenv("TEST_DB_URL"));
        registry.add("spring.datasource.username", () -> System.getenv().getOrDefault("TEST_DB_USERNAME", "menu_app"));
        registry.add("spring.datasource.password", () -> System.getenv().getOrDefault("TEST_DB_PASSWORD", ""));
        registry.add("app.scheduler.enabled", () -> "false"); // 시계를 테스트가 직접 움직인다
        registry.add("app.catalog.source", () -> "tsv"); // 개발·테스트용 카탈로그 (docs/CONTRACT.md §3.4)
    }

    @Autowired protected MockMvc mvc;
    @Autowired protected JdbcTemplate jdbc;
    @Autowired protected MutableClock clock;
    @Autowired protected ObjectMapper mapper;
    @Autowired protected ScriptedRandom random;
    @Autowired protected com.todaymeokkit.config.RateLimitFilter rateLimit;

    /** 방 관련 데이터만 지운다. 카탈로그(menu, menu_alias)는 마이그레이션 시드를 유지한다. */
    @BeforeEach
    protected void cleanDatabase() {
        clock.set(T0);
        random.reset();
        rateLimit.reset();
        jdbc.update("UPDATE battle_room SET host_participant_id = NULL");
        jdbc.update("UPDATE participant SET merged_into = NULL");
        for (String table : new String[]{"room_grid_item", "room_decision", "game_player", "room_game", "ballot", "room_phase",
                "room_menu", "participant", "battle_room", "guest_identity", "group_menu", "group_member", "menu_group", "app_user"}) {
            jdbc.update("DELETE FROM " + table);
        }
        cleanCatalogTables();
        // 교체 추천으로 카탈로그에 올라간 메뉴 (참조하는 행을 지운 뒤)
        jdbc.update("DELETE FROM menu WHERE default_position IS NULL AND source_ref LIKE 'group:%'");
        // Menu Data Builder 테스트 행(확장 메뉴)과 그 별칭
        jdbc.update("DELETE a FROM menu_alias a JOIN menu m ON m.id = a.menu_id WHERE m.source_ref LIKE 'mfds-nutri-std:%'");
        jdbc.update("DELETE FROM menu WHERE default_position IS NULL AND source_ref LIKE 'mfds-nutri-std:%'");
    }

    /**
     * V4 카탈로그 테이블을 비우고 기본 메뉴를 마이그레이션 직후 상태로 되돌린다 (docs/CONTRACT.md §2).
     * 카탈로그를 DB에 넣는 테스트는 source_ref 'catalog:*'로 메뉴를 추가한다.
     */
    protected void cleanCatalogTables() {
        for (String table : new String[]{"room_grid_item", "menu_independent_option", "menu_reason_option", "menu_feature_policy",
                "menu_feature", "reason", "tag_relation", "feature_tag"}) {
            jdbc.update("DELETE FROM " + table);
        }
        jdbc.update("DELETE FROM menu_alias WHERE catalog_status IS NOT NULL");
        jdbc.update("DELETE FROM menu WHERE default_position IS NULL AND source_ref LIKE 'catalog:%'");
        jdbc.update("UPDATE menu SET catalog_key = NULL, family_key = NULL, display_category = NULL, active = TRUE, "
                + "grid_eligible = FALSE, search_eligible = TRUE, expand_eligible = FALSE, expand_order = NULL, "
                + "variant_weight = 0, exposure_group = NULL, mapping_status = NULL, original_category = NULL, "
                + "image_status = NULL, image_note = NULL, feature_status = NULL, catalog_version = NULL "
                + "WHERE catalog_key IS NOT NULL OR family_key IS NOT NULL");
        jdbc.update("DELETE FROM menu_family");
    }

    // ------------------------------------------------------------ HTTP helpers

    protected JsonNode json(MvcResult r) throws Exception {
        return mapper.readTree(r.getResponse().getContentAsString());
    }

    protected JsonNode json(ResultActions a) throws Exception {
        return json(a.andReturn());
    }

    protected void captureCookie(Browser b, MvcResult r) {
        for (String h : r.getResponse().getHeaders("Set-Cookie")) {
            if (h.startsWith(GuestService.COOKIE + "=")) {
                String value = h.substring(GuestService.COOKIE.length() + 1, h.indexOf(';'));
                b.guest = value.isEmpty() ? null : new Cookie(GuestService.COOKIE, value);
            }
        }
    }

    protected ResultActions post(Browser b, String url, String body) throws Exception {
        MockHttpServletRequestBuilder req = MockMvcRequestBuilders.post(url).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(body == null ? "" : body);
        if (b.cookies().length > 0) req.cookie(b.cookies());
        if (b.session != null) req.session(b.session);
        return mvc.perform(req);
    }

    protected ResultActions getAs(Browser b, String url) throws Exception {
        MockHttpServletRequestBuilder req = MockMvcRequestBuilders.get(url);
        if (b.cookies().length > 0) req.cookie(b.cookies());
        if (b.session != null) req.session(b.session);
        return mvc.perform(req);
    }

    protected String createRoom(Browser host, String nickname) throws Exception {
        MvcResult r = post(host, "/api/rooms", "{\"nickname\":\"" + nickname + "\"}")
                .andExpect(status().isCreated()).andReturn();
        captureCookie(host, r);
        return json(r).get("code").asText();
    }

    protected ResultActions join(Browser b, String code, String nickname) throws Exception {
        ResultActions a = post(b, "/api/rooms/" + code + "/participants", "{\"nickname\":\"" + nickname + "\"}");
        captureCookie(b, a.andReturn());
        return a;
    }

    /** 가입 후 이 브라우저에서 로그인. 로그인 세션을 browser.session에 담는다. */
    protected MvcResult signupAndLogin(Browser b, String username, String displayName) throws Exception {
        mvc.perform(MockMvcRequestBuilders.post("/signup").with(csrf())
                        .param("username", username).param("displayName", displayName)
                        .param("password", "password-123").param("passwordConfirm", "password-123"))
                .andExpect(status().is3xxRedirection());
        return login(b, username, "password-123");
    }

    protected MvcResult login(Browser b, String username, String password) throws Exception {
        MockHttpServletRequestBuilder req = MockMvcRequestBuilders.post("/login").with(csrf())
                .param("username", username).param("password", password);
        if (b.guest != null) req.cookie(b.cookies());
        if (b.session != null) req.session(b.session);
        MvcResult r = mvc.perform(req).andReturn();
        captureCookie(b, r);
        b.session = (org.springframework.mock.web.MockHttpSession) r.getRequest().getSession(false);
        return r;
    }

    /** 브라우저 한 개(게스트 쿠키 하나)를 흉내 낸다. */
    public static final class Browser {
        public Cookie guest;
        public org.springframework.mock.web.MockHttpSession session;
        /** 'en'이면 영어 모드(홈 메뉴에서 English를 고른 브라우저) */
        public String lang;

        public Cookie[] cookies() {
            java.util.List<Cookie> out = new java.util.ArrayList<>();
            if (guest != null) out.add(guest);
            if (lang != null) out.add(new Cookie("lang", lang));
            return out.toArray(new Cookie[0]);
        }
    }
}
