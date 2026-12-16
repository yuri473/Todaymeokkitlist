package com.todaymeokkit.account;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.todaymeokkit.support.MySqlIntegrationTest;
import com.todaymeokkit.support.RequiresMySql;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

/** B3 QA: 프로필 닉네임 저장(C3)·로그인/가입 항목 오류(C1·C2)·오류 화면(E1~E4)과 그 보안 경계. */
@RequiresMySql
class ProfileQaTest extends MySqlIntegrationTest {

    private MvcResult rename(Browser b, String name, boolean withCsrf) throws Exception {
        MockHttpServletRequestBuilder req = MockMvcRequestBuilders.post("/profile").param("displayName", name);
        if (withCsrf) req.with(csrf());
        if (b.session != null) req.session(b.session);
        return mvc.perform(req).andReturn();
    }

    private String body(MvcResult r) throws Exception {
        return r.getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    private String storedName(String username) {
        return jdbc.queryForObject("SELECT display_name FROM app_user WHERE username = ?", String.class, username);
    }

    @Test
    void memberRenamesAndNewRoomsUseTheNewName() throws Exception {
        Browser b = new Browser();
        signupAndLogin(b, "minji", "민지");

        MvcResult r = rename(b, "  민지짱  ", true);
        assertThat(r.getResponse().getStatus()).isEqualTo(302);
        assertThat(r.getResponse().getRedirectedUrl()).isEqualTo("/profile?saved");
        assertThat(storedName("minji")).isEqualTo("민지짱");

        // 같은 로그인 세션에서 바로 반영: 프로필 화면과 새 방의 기본 닉네임
        String profile = body(getAs(b, "/profile?saved").andExpect(status().isOk()).andReturn());
        assertThat(profile).contains("민지짱").contains("닉네임을 저장했어요").contains("class=\"toast\"");
        getAs(b, "/rooms/new").andExpect(model().attribute("nickname", "민지짱"));
        // 다시 로그인해도 유지
        Browser again = new Browser();
        login(again, "minji", "password-123");
        getAs(again, "/profile").andExpect(model().attribute("displayName", "민지짱"));
    }

    @Test
    void invalidNicknameShowsFieldErrorAndKeepsOldName() throws Exception {
        Browser b = new Browser();
        signupAndLogin(b, "jisu1", "지수");
        for (String bad : new String[] {"민", "가".repeat(21), "줄\n바꿈", "   ", ""}) {
            MvcResult r = rename(b, bad, true);
            assertThat(r.getResponse().getStatus()).as(bad).isEqualTo(400);
            assertThat(body(r)).contains("class=\"field-error\"").contains("aria-invalid=\"true\"")
                    .contains("닉네임은 2–20자로 입력해 주세요."); // UX V4 §4: '표시 이름'을 '닉네임'으로 통일
        }
        assertThat(storedName("jisu1")).isEqualTo("지수");
    }

    @Test
    void nicknameIsEscapedOnScreen() throws Exception {
        Browser b = new Browser();
        signupAndLogin(b, "hacker1", "해커");
        rename(b, "<img src=x>", true);
        String profile = body(getAs(b, "/profile").andReturn());
        assertThat(profile).contains("&lt;img src=x&gt;").doesNotContain("<img src=x>");
    }

    @Test
    void renameNeedsCsrfAndLogin() throws Exception {
        Browser b = new Browser();
        signupAndLogin(b, "yuna1", "유나");
        assertThat(rename(b, "유나짱", false).getResponse().getStatus()).isEqualTo(403);
        assertThat(storedName("yuna1")).isEqualTo("유나");

        MvcResult anon = rename(new Browser(), "손님", true);
        assertThat(anon.getResponse().getRedirectedUrl()).isEqualTo("/login");
        // 게스트 프로필에는 닉네임 폼이 없다 (계정 삭제 등 미확정 기능도 없다)
        String guest = body(mvc.perform(MockMvcRequestBuilders.get("/profile")).andReturn());
        assertThat(guest).doesNotContain("name=\"displayName\"").contains("/login");
    }

    @Test
    void signupAndLoginMarkInvalidFields() throws Exception {
        String signup = body(mvc.perform(MockMvcRequestBuilders.post("/signup").with(csrf())
                        .param("username", "AB").param("displayName", "민지")
                        .param("password", "password-123").param("passwordConfirm", "password-124"))
                .andExpect(status().isBadRequest()).andReturn());
        assertThat(signup).contains("id=\"username-error\" class=\"field-error\"")
                .contains("id=\"passwordConfirm-error\" class=\"field-error\"")
                .doesNotContain("id=\"displayName-error\"");
        // 틀린 칸(아이디·비밀번호 확인)만 aria-invalid
        assertThat(signup.split("aria-invalid=\"true\"", -1)).hasSize(3);

        String login = body(mvc.perform(MockMvcRequestBuilders.get("/login?error")).andReturn());
        assertThat(login).contains("banner error").contains("aria-invalid=\"true\"");
        assertThat(body(mvc.perform(MockMvcRequestBuilders.get("/login")).andReturn())).doesNotContain("aria-invalid");
    }

    @Test
    void errorAndNoticePagesUseErrorLayout() throws Exception {
        for (int code : new int[] {404, 403, 500}) {
            MvcResult page = mvc.perform(MockMvcRequestBuilders.get("/error").accept(MediaType.TEXT_HTML)
                    .requestAttr("jakarta.servlet.error.status_code", code)).andReturn();
            String html = body(page);
            assertThat(html).as("" + code).contains("class=\"error-page\"").contains("error-plate")
                    .contains(page.getResponse().getHeader("X-Request-Id")).contains("오류 코드 " + code);
        }
        String gone = body(mvc.perform(MockMvcRequestBuilders.get("/join/ZZZZZZ"))
                .andExpect(status().isNotFound()).andReturn());
        assertThat(gone).contains("class=\"error-page\"").contains("방을 찾을 수 없어요").contains("/rooms/new");
    }
}
