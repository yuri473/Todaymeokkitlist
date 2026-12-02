package com.todaymeokkit.support;

import jakarta.servlet.http.Cookie;
import java.time.Instant;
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
    }

    @DynamicPropertySource
    static void datasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> System.getenv("TEST_DB_URL"));
        registry.add("spring.datasource.username", () -> System.getenv().getOrDefault("TEST_DB_USERNAME", "menu_app"));
        registry.add("spring.datasource.password", () -> System.getenv().getOrDefault("TEST_DB_PASSWORD", ""));
    }

    @Autowired protected MockMvc mvc;
    @Autowired protected JdbcTemplate jdbc;
    @Autowired protected MutableClock clock;

    /** 방 관련 데이터만 지운다. 카탈로그(menu, menu_alias)는 마이그레이션 시드를 유지한다. */
    @BeforeEach
    void cleanDatabase() {
        clock.set(T0);
        jdbc.update("UPDATE battle_room SET host_participant_id = NULL");
        jdbc.update("UPDATE participant SET merged_into = NULL");
        for (String table : new String[]{"room_decision", "game_player", "room_game", "ballot", "room_phase",
                "room_menu", "participant", "battle_room", "guest_identity"}) {
            jdbc.update("DELETE FROM " + table);
        }
    }

    /** 브라우저 한 개(게스트 쿠키 하나)를 흉내 낸다. */
    public static final class Browser {
        public Cookie guest;

        public Cookie[] cookies() {
            return guest == null ? new Cookie[0] : new Cookie[]{guest};
        }
    }
}
