package com.todaymeokkit.duel;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.todaymeokkit.support.MySqlIntegrationTest;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

/** 메뉴 배틀 API: 로그인 없이 쿠키로 참가, 서버 채점, 음식 DB·방·기록 테이블과 분리. */
class DuelApiTest extends MySqlIntegrationTest {
    @Autowired DuelStore store;

    /** 브라우저 한 개(배틀 참가 쿠키만 가짐). */
    static final class Player {
        Cookie duel;
    }

    @BeforeEach
    void clearDuels() {
        store.clear();
    }

    private ResultActions call(Player p, String url, String body) throws Exception {
        MockHttpServletRequestBuilder req = MockMvcRequestBuilders.post(url).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(body == null ? "" : body);
        if (p.duel != null) req.cookie(p.duel);
        ResultActions a = mvc.perform(req);
        MvcResult r = a.andReturn();
        for (String h : r.getResponse().getHeaders("Set-Cookie")) {
            if (h.startsWith(DuelService.COOKIE + "=")) {
                String v = h.substring(DuelService.COOKIE.length() + 1, h.indexOf(';'));
                p.duel = v.isEmpty() ? null : new Cookie(DuelService.COOKIE, v);
            }
        }
        return a;
    }

    private JsonNode state(Player p, String code) throws Exception {
        MockHttpServletRequestBuilder req = get("/api/duels/" + code);
        if (p.duel != null) req.cookie(p.duel);
        return json(mvc.perform(req).andExpect(status().isOk()));
    }

    private void tick(long ms) { clock.set(clock.instant().plusMillis(ms)); }

    @Test
    void fullBattleWithoutLoginAndNothingStoredInDatabase() throws Exception {
        long roomsBefore = jdbc.queryForObject("SELECT COUNT(*) FROM battle_room", Long.class);
        long guestsBefore = jdbc.queryForObject("SELECT COUNT(*) FROM guest_identity", Long.class);
        long menusBefore = jdbc.queryForObject("SELECT COUNT(*) FROM menu", Long.class);
        Player host = new Player(), guest = new Player();

        MvcResult created = call(host, "/api/duels", "{\"nickname\":\"민지\"}").andExpect(status().isCreated()).andReturn();
        String code = json(created).get("code").asText();
        String setCookie = created.getResponse().getHeader("Set-Cookie");
        assertThat(setCookie).contains("HttpOnly").contains("SameSite=Lax").contains("Path=/api/duels/" + code);

        // 쿠키 없는 방문자에게는 참가 전 상태(me=null)만 보인다
        assertThat(state(guest, code).get("me").isNull()).isTrue();
        call(guest, "/api/duels/" + code + "/players", "{\"nickname\":\"준호\"}").andExpect(status().isOk());
        call(guest, "/api/duels/" + code + "/players", "{\"nickname\":\"다른이름\"}") // 재접속: 같은 사람
                .andExpect(jsonPath("$.me.nickname").value("준호"));

        // 사진 검색 키가 없는 기본 설정: 검색은 꺼져 있고 사진 없이 진행
        mvc.perform(get("/api/duels/" + code + "/photos").param("q", "허니콤보").cookie(host.duel))
                .andExpect(jsonPath("$.enabled").value(false)).andExpect(jsonPath("$.photos.length()").value(0));
        // 키가 없어도 카탈로그에 사진이 있는 메뉴는 저장소 사진을 쓴다.
        mvc.perform(get("/api/duels/" + code + "/photos").param("q", "떡볶이").cookie(host.duel))
                .andExpect(jsonPath("$.enabled").value(true)).andExpect(jsonPath("$.photos[0].id").value("food.tteokbokki-01"));
        call(host, "/api/duels/" + code + "/cheer", "{\"name\":\"떡볶이\"}").andExpect(status().isOk());
        call(guest, "/api/duels/" + code + "/cheer", "{\"name\":\"<b>피자</b>\"}")
                .andExpect(jsonPath("$.candidates[1].name").value("<b>피자</b>")); // 그대로 저장, 화면은 textContent

        call(guest, "/api/duels/" + code + "/start", "{}").andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("DUEL_HOST_ONLY"));
        random.script(0, 1000, 8, 7, 6, 5, 4, 3, 2, 1); // 5초 맞추기
        call(host, "/api/duels/" + code + "/start", "{}").andExpect(jsonPath("$.phase").value("REVEAL"))
                .andExpect(jsonPath("$.round.game").value("FIVE_SECONDS"));

        call(host, "/api/duels/" + code + "/ready", null).andExpect(status().isOk());
        call(guest, "/api/duels/" + code + "/ready", null).andExpect(jsonPath("$.phase").value("PLAYING"))
                .andExpect(jsonPath("$.round.startsInMs").value(3000));
        tick(3000);

        call(host, "/api/duels/" + code + "/begin", null).andExpect(jsonPath("$.signalMs").value(3000));
        call(host, "/api/duels/" + code + "/begin", null).andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("DUEL_ATTEMPT_USED"));
        call(guest, "/api/duels/" + code + "/begin", null).andExpect(status().isOk());
        tick(5200);
        call(host, "/api/duels/" + code + "/submit", "{\"taps\":[{\"t\":5120.4,\"n\":0}]}").andExpect(status().isOk());
        call(guest, "/api/duels/" + code + "/submit", "{\"taps\":[{\"t\":4950,\"n\":0}]}")
                .andExpect(jsonPath("$.phase").value("RESULT"))
                .andExpect(jsonPath("$.result.type").value("WIN"))
                .andExpect(jsonPath("$.result.menu").value("<b>피자</b>"))
                .andExpect(jsonPath("$.played.rows[0].score").value(50))
                .andExpect(jsonPath("$.played.rows[1].score").value(120));

        call(host, "/api/duels/" + code + "/again", null).andExpect(jsonPath("$.phase").value("LOBBY"));
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM battle_room", Long.class)).isEqualTo(roomsBefore);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM guest_identity", Long.class)).isEqualTo(guestsBefore);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM menu", Long.class)).isEqualTo(menusBefore);
    }

    @Test
    void validationErrorsAndUnknownRooms() throws Exception {
        Player p = new Player();
        call(p, "/api/duels", "{\"nickname\":\"x\"}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"))
                .andExpect(jsonPath("$.error.fields.nickname").exists());
        assertThat(p.duel).isNull();
        mvc.perform(get("/api/duels/" + "Z".repeat(16))).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("DUEL_NOT_FOUND"));
        mvc.perform(get("/api/duels/bad!")).andExpect(status().isNotFound());
        String code = json(call(p, "/api/duels", "{\"nickname\":\"민지\"}")).get("code").asText();
        call(new Player(), "/api/duels/" + code + "/cheer", "{\"name\":\"떡볶이\"}").andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("DUEL_NOT_JOINED"));
        call(p, "/api/duels/" + code + "/cheer", "{\"name\":\"" + "가".repeat(41) + "\"}").andExpect(status().isBadRequest());
        // CSRF 토큰이 없으면 거절
        mvc.perform(MockMvcRequestBuilders.post("/api/duels").contentType(MediaType.APPLICATION_JSON)
                .content("{\"nickname\":\"민지\"}")).andExpect(status().isForbidden());
    }

    @Test
    void malformedSubmitIsRejectedAndTooManyTapsRefused() throws Exception {
        Player host = new Player(), guest = new Player();
        String code = json(call(host, "/api/duels", "{\"nickname\":\"민지\"}")).get("code").asText();
        call(guest, "/api/duels/" + code + "/players", "{\"nickname\":\"준호\"}");
        call(host, "/api/duels/" + code + "/cheer", "{\"name\":\"떡볶이\"}");
        call(guest, "/api/duels/" + code + "/cheer", "{\"name\":\"피자\"}");
        call(host, "/api/duels/" + code + "/start", "{}");
        call(host, "/api/duels/" + code + "/ready", null);
        call(guest, "/api/duels/" + code + "/ready", null);
        call(host, "/api/duels/" + code + "/submit", "{\"taps\":[]}").andExpect(status().isConflict()); // 아직 시작 전
        tick(3000);
        call(host, "/api/duels/" + code + "/begin", null);
        String many = "{\"taps\":[" + "{\"t\":1,\"n\":0},".repeat(60) + "{\"t\":1,\"n\":0}]}";
        call(host, "/api/duels/" + code + "/submit", many).andExpect(status().isBadRequest());
        call(host, "/api/duels/" + code + "/submit", "{\"taps\":[{\"t\":null}]}").andExpect(status().isBadRequest());
        call(host, "/api/duels/" + code + "/leave", null).andExpect(status().isConflict()); // 경기 중에는 못 나감
    }

    @Test
    void pagesRenderAndCanonicalizeCodes() throws Exception {
        mvc.perform(get("/duels")).andExpect(status().isOk());
        Player p = new Player();
        String code = json(call(p, "/api/duels", "{\"nickname\":\"민지\"}")).get("code").asText();
        mvc.perform(get("/duels/" + code)).andExpect(status().isOk());
        mvc.perform(get("/duels/" + code.toLowerCase())).andExpect(status().is3xxRedirection());
        mvc.perform(get("/duels/join").param("code", "http://localhost/duels/" + code)).andExpect(status().is3xxRedirection());
        mvc.perform(get("/duels/join").param("code", "???")).andExpect(status().is3xxRedirection());
        mvc.perform(get("/duels/" + "Z".repeat(16))).andExpect(status().isOk()); // 없는 방은 화면이 E3 안내
        mvc.perform(get("/duels/bad!")).andExpect(status().isNotFound());
    }
}
