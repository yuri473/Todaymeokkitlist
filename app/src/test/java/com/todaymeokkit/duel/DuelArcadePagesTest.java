package com.todaymeokkit.duel;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.todaymeokkit.support.MySqlIntegrationTest;
import jakarta.servlet.http.Cookie;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

/**
 * 메뉴 배틀 픽셀 아케이드 화면: 배틀 전용 머리(arcade.css)로 끝까지 그려지고,
 * duel.js가 찾는 요소가 모두 있으며, 일반 서비스 셸(app.css·하단 탭)은 섞이지 않는다.
 */
class DuelArcadePagesTest extends MySqlIntegrationTest {
    @Autowired DuelStore store;

    @BeforeEach
    void clearDuels() {
        store.clear();
    }

    private String page(String url, Cookie... cookies) throws Exception {
        var req = get(url);
        if (cookies.length > 0) req.cookie(cookies);
        String html = mvc.perform(req).andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(html.trim()).as("페이지가 중간에 끊기지 않고 끝까지 그려진다").endsWith("</html>");
        assertThat(html).contains("/css/arcade.css").doesNotContain("/css/app.css").doesNotContain("class=\"tabbar\"");
        return html;
    }

    @Test
    void entryShowsTitleModeAndReadySteps() throws Exception {
        String html = page("/duels");
        assertThat(html).contains("id=\"step-title\"", "id=\"step-mode\"", "id=\"step-ready\"", "id=\"play-btn\"",
                "id=\"create-form\"", "id=\"nickname\"", "action=\"/duels/join\"", "MENU", "BATTLE");
        assertThat(html).doesNotContain("id=\"code-error\"");
    }

    @Test
    void joinErrorIsShownInsideTheModeStep() throws Exception {
        String html = page("/duels?joinError");
        assertThat(html).contains("id=\"code-error\"", "링크나 코드를 다시 확인해 주세요.");
    }

    @Test
    void roomHasEveryScreenTheScriptDrives() throws Exception {
        String body = mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/duels").with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{\"nickname\":\"민지\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        String code = body.replaceAll("(?s).*\"code\"\\s*:\\s*\"([A-Z0-9]+)\".*", "$1");
        String html = page("/duels/" + code);
        for (String id : new String[] {"loading-view", "join-view", "gone-view", "lobby-view", "shop-view", "stage-view", "result-view",
                "hud-back", "cheer-grid", "ready-list", "start-btn", "ready-summary", "add-form", "add-name", "photo-picker",
                "quick-shelf", "room-shelf", "early-dialog", "leave-dialog", "lock-dialog", "play-area", "stage-btn", "slot",
                "winner", "scoreboard", "win-rule", "again-btn", "offline", "toast"}) {
            assertThat(html).as(id).contains("id=\"" + id + "\"");
        }
        assertThat(html).contains("data-code=\"" + code + "\"", "/js/duel-core.js", "/js/duel.js", "/img/arcade/sprites.svg#");
    }

    @Test
    void englishFromTheLanguageCookie() throws Exception {
        String html = page("/duels", new Cookie("lang", "en"));
        assertThat(html).contains("One game decides dinner", "Create a new room", "Join a friend&#39;s room");
    }
}
