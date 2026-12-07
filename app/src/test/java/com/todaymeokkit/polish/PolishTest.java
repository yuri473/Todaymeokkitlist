package com.todaymeokkit.polish;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.todaymeokkit.support.MySqlIntegrationTest;
import com.todaymeokkit.support.RequiresMySql;
import jakarta.servlet.http.Cookie;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

/** 영어 UI의 서버 메시지, 오류 화면, 요청 제한 (명세 §9, T02·T15). */
@RequiresMySql
class PolishTest extends MySqlIntegrationTest {
    static final Pattern HANGUL = Pattern.compile("[\\uAC00-\\uD7A3]");

    private final List<String> leaks = new ArrayList<>();

    private void noKorean(String where, ResultActions a) throws Exception {
        String body = a.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        if (HANGUL.matcher(body).find()) leaks.add(where + ": " + body);
    }

    @Test
    void englishModeHasNoKoreanInServerMessages() throws Exception {
        Browser host = new Browser(), friend = new Browser();
        host.lang = "en";
        friend.lang = "en";
        String code = createRoom(host, "Minji");
        String r = "/api/rooms/" + code;
        noKorean("start alone", post(host, r + "/start", "{}").andExpect(status().isConflict()));
        noKorean("bad title", mvc.perform(MockMvcRequestBuilders.put(r + "/settings").with(csrf()).cookie(host.cookies())
                .contentType("application/json").content("{\"title\":\"x\"}")));
        noKorean("blank title (validation)", mvc.perform(MockMvcRequestBuilders.put(r + "/settings").with(csrf()).cookie(host.cookies())
                .contentType("application/json").content("{\"title\":\"\"}")));
        noKorean("bad json", post(host, r + "/start", "{oops"));
        Browser outsider = new Browser();
        outsider.lang = "en";
        noKorean("outsider", getAs(outsider, r));
        noKorean("no csrf", mvc.perform(MockMvcRequestBuilders.post("/api/rooms").cookie(new Cookie("lang", "en"))
                .contentType("application/json").content("{}")));
        noKorean("login required", mvc.perform(MockMvcRequestBuilders.get("/api/me/rooms").cookie(new Cookie("lang", "en"))));
        noKorean("csv rows", mvc.perform(MockMvcRequestBuilders.multipart(r + "/menu-imports")
                .file(new MockMultipartFile("file", "m.csv", "text/csv",
                        "name,category\nMalatang,VIETNAMESE\nPho2,OTHER\nPho2,OTHER\n".getBytes(StandardCharsets.UTF_8)))
                .with(csrf()).cookie(host.cookies())));
        noKorean("csv type", mvc.perform(MockMvcRequestBuilders.multipart(r + "/menu-imports")
                .file(new MockMultipartFile("file", "m.txt", "text/plain", "x".getBytes())).with(csrf()).cookie(host.cookies())));
        join(friend, code, "Junho");
        noKorean("host only", post(friend, r + "/start", "{}"));
        post(host, r + "/start", "{}");
        String phase = json(getAs(host, r)).get("phaseId").asText();
        JsonNode menus = json(getAs(host, r)).get("menus");
        String four = "{\"menus\":[" + String.join(",", List.of(0, 1, 2, 3).stream()
                .map(i -> "{\"menuId\":\"" + menus.get(i).get("id").asText() + "\"}").toList()) + "]}";
        noKorean("too many", post(host, r + "/phases/" + phase + "/ballots", four));
        noKorean("no category", post(host, r + "/phases/" + phase + "/ballots", "{\"menus\":[{\"customName\":\"Mystery\"}]}"));
        post(host, r + "/phases/" + phase + "/ballots", "{\"menus\":[]}");
        noKorean("locked", post(host, r + "/phases/" + phase + "/ballots", "{\"menus\":[{\"menuId\":\"" + menus.get(0).get("id").asText() + "\"}]}"));
        noKorean("stale phase", post(host, r + "/phases/999999/ballots", "{\"menus\":[]}"));
        // MVC 폼 오류
        MvcResult form = mvc.perform(MockMvcRequestBuilders.post("/rooms").with(csrf()).cookie(new Cookie("lang", "en"))
                .param("nickname", "x")).andReturn();
        assertThat(form.getModelAndView().getModel().get("error").toString()).isEqualTo("Nicknames must be 2–20 characters.");

        assertThat(leaks).as("영어 모드에 한국어가 남은 응답").isEmpty();
        // 한국어 모드는 원문 그대로
        post(new Browser(), "/api/rooms", "{\"nickname\":\"a\"}")
                .andExpect(jsonPath("$.error.message").value("닉네임은 2–20자로 입력해 주세요."));
    }

    @Test
    void unknownPathIs404PageWithRequestIdNotLogin() throws Exception {
        MvcResult r = mvc.perform(MockMvcRequestBuilders.get("/no-such-page")).andExpect(status().isNotFound()).andReturn();
        String id = r.getResponse().getHeader("X-Request-Id");
        assertThat(id).isNotBlank();
        // 브라우저가 받는 오류 화면(HTML)에 응답 헤더와 같은 오류 ID가 보인다
        MvcResult page = mvc.perform(MockMvcRequestBuilders.get("/error").accept(org.springframework.http.MediaType.TEXT_HTML)
                .requestAttr("jakarta.servlet.error.status_code", 404)).andReturn();
        String pageId = page.getResponse().getHeader("X-Request-Id");
        assertThat(page.getResponse().getContentAsString(StandardCharsets.UTF_8)).contains(pageId).contains("페이지를 찾을 수 없어요");
        // 보호된 화면은 여전히 로그인으로
        mvc.perform(MockMvcRequestBuilders.get("/me/rooms")).andExpect(status().is3xxRedirection());
    }

    @Test
    void createAndJoinAreRateLimitedPerIp() throws Exception {
        for (int i = 0; i < 20; i++) post(new Browser(), "/api/rooms", "{\"nickname\":\"민지\"}").andExpect(status().isCreated());
        Browser b = new Browser();
        b.lang = "en";
        post(b, "/api/rooms", "{\"nickname\":\"민지\"}").andExpect(status().isTooManyRequests())
                .andExpect(header().string("Retry-After", "60"))
                .andExpect(jsonPath("$.error.code").value("RATE_LIMITED"))
                .andExpect(jsonPath("$.error.message").value("Too many requests. Please try again in a moment."));
        mvc.perform(MockMvcRequestBuilders.post("/rooms").with(csrf()).param("nickname", "민지"))
                .andExpect(status().isTooManyRequests());
        // 조회는 제한하지 않는다
        getAs(new Browser(), "/api/rooms/active").andExpect(status().isOk());
        clock.advance(Duration.ofSeconds(61));
        post(new Browser(), "/api/rooms", "{\"nickname\":\"민지\"}").andExpect(status().isCreated());
    }
}
