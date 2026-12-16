package com.todaymeokkit.account;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.todaymeokkit.support.MySqlIntegrationTest;
import com.todaymeokkit.support.RequiresMySql;
import java.time.Duration;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

/** 인수 테스트 T01, T08과 가입·로그인 규칙 (명세 §3, §11). */
@RequiresMySql
class AccountFlowTest extends MySqlIntegrationTest {

    private String menuId(Browser b, String code, String name) throws Exception {
        for (JsonNode m : json(getAs(b, "/api/rooms/" + code)).get("menus")) {
            if (m.get("name").asText().equals(name)) return m.get("id").asText();
        }
        throw new AssertionError(name);
    }

    private String phaseId(Browser b, String code) throws Exception {
        return json(getAs(b, "/api/rooms/" + code)).get("phaseId").asText();
    }

    private void ballot(Browser b, String code, String body) throws Exception {
        post(b, "/api/rooms/" + code + "/phases/" + phaseId(b, code) + "/ballots", body)
                .andExpect(status().is2xxSuccessful());
    }

    // ------------------------------------------------------------ 가입·로그인

    @Nested
    class SignupLogin {
        @Test
        void signupValidation() throws Exception {
            mvc.perform(MockMvcRequestBuilders.post("/signup").with(csrf()).param("username", "AB").param("displayName", "민")
                            .param("password", "short").param("passwordConfirm", "short"))
                    .andExpect(status().isBadRequest())
                    .andExpect(model().attribute("errors", org.hamcrest.Matchers.allOf(
                            org.hamcrest.Matchers.hasKey("username"), org.hamcrest.Matchers.hasKey("displayName"),
                            org.hamcrest.Matchers.hasKey("password"))));
            // 72바이트 초과 (한글 25자 = 75바이트)
            mvc.perform(MockMvcRequestBuilders.post("/signup").with(csrf()).param("username", "minji").param("displayName", "민지")
                            .param("password", "가".repeat(25)).param("passwordConfirm", "가".repeat(25)))
                    .andExpect(status().isBadRequest());
            signupAndLogin(new Browser(), "minji", "민지");
            mvc.perform(MockMvcRequestBuilders.post("/signup").with(csrf()).param("username", "minji").param("displayName", "다른")
                            .param("password", "password-123").param("passwordConfirm", "password-123"))
                    .andExpect(status().isBadRequest())
                    .andExpect(model().attribute("errors", org.hamcrest.Matchers.hasEntry("username", "signup.error.taken")));
            // 비밀번호는 BCrypt 해시로만 저장
            assertThat(jdbc.queryForObject("SELECT password_hash FROM app_user WHERE username='minji'", String.class))
                    .startsWith("$2");
        }

        @Test
        void historyRequiresLoginAndLoginRotatesSession() throws Exception {
            mvc.perform(get("/me/rooms")).andExpect(status().is3xxRedirection())
                    .andExpect(redirectedUrlPattern("**/login"));
            mvc.perform(get("/api/me/rooms")).andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.error.code").value("LOGIN_REQUIRED"));

            Browser b = new Browser();
            b.session = new org.springframework.mock.web.MockHttpSession();
            String before = b.session.getId();
            signupAndLogin(b, "junho", "준호");
            assertThat(b.session.getId()).isNotEqualTo(before); // 세션 고정 공격 방지
            getAs(b, "/me/rooms").andExpect(status().isOk()).andExpect(view().name("me/rooms"));
        }

        @Test
        void wrongPasswordIsGenericAndLimited() throws Exception {
            signupAndLogin(new Browser(), "suah", "수아");
            for (int i = 0; i < 5; i++) {
                MvcResult r = login(new Browser(), "suah", "wrong-password");
                assertThat(r.getResponse().getRedirectedUrl()).startsWith("/login?error");
            }
            MvcResult unknown = login(new Browser(), "nobody", "wrong-password");
            assertThat(unknown.getResponse().getRedirectedUrl()).startsWith("/login?error"); // 같은 안내
            // 6번째는 맞는 비밀번호여도 잠김
            assertThat(login(new Browser(), "suah", "password-123").getResponse().getRedirectedUrl())
                    .isEqualTo("/login?locked");
            clock.advance(Duration.ofMinutes(5).plusSeconds(1));
            assertThat(login(new Browser(), "suah", "password-123").getResponse().getRedirectedUrl())
                    .doesNotContain("login");
        }
    }

    // ------------------------------------------------------------ T01 가져오기

    @Nested
    class T01_Import {
        @Test
        void guestRoomsImportOnceAndWorkOnOtherDevice() throws Exception {
            Browser minji = new Browser(), junho = new Browser();
            // 완료 방 하나
            String done = createRoom(minji, "민지");
            join(junho, done, "준호");
            post(minji, "/api/rooms/" + done + "/start", "{}").andExpect(status().isOk());
            String pizza = menuId(minji, done, "스테이크");
            ballot(minji, done, "{\"menus\":[{\"menuId\":\"" + pizza + "\"}]}");
            ballot(junho, done, "{\"menus\":[]}"); // → VETO (스테이크만)
            ballot(minji, done, "{\"vetoes\":[]}");
            ballot(junho, done, "{\"vetoes\":[]}"); // → 스테이크 하나 생존 → 확정
            // 진행 중 방 하나 (대기실)
            String open = createRoom(minji, "민지");
            join(junho, open, "준호");

            MvcResult r = signupAndLogin(minji, "minji", "민지");
            assertThat(r.getResponse().getRedirectedUrl()).endsWith("/me/rooms");
            assertThat(minji.guest).isNull(); // 게스트 쿠키 삭제
            getAs(minji, "/me/rooms").andExpect(model().attribute("importedRooms", 2));
            JsonNode history = json(getAs(minji, "/api/me/rooms"));
            assertThat(history.get("active").get(0).get("code").asText()).isEqualTo(open);
            assertThat(history.get("active").get(0).get("host").asBoolean()).isTrue();
            assertThat(history.get("past").get(0).get("finalMenu").asText()).isEqualTo("스테이크");

            // 다른 기기: 같은 계정으로 로그인 → 방장 조작 가능, 다시 가져오지 않음
            Browser otherDevice = new Browser();
            login(otherDevice, "minji", "password-123");
            getAs(otherDevice, "/me/rooms").andExpect(model().attributeDoesNotExist("importedRooms"));
            post(otherDevice, "/api/rooms/" + open + "/start", "{}").andExpect(status().isOk())
                    .andExpect(jsonPath("$.self.host").value(true));

            // 로그아웃 뒤 이전 게스트 토큰으로는 방을 열 수 없다
            String oldToken = jdbc.queryForObject("SELECT COUNT(*) FROM guest_identity WHERE claimed_by IS NOT NULL", String.class);
            assertThat(oldToken).isEqualTo("1");
        }

        @Test
        void oldGuestTokenCannotReopenAfterLogout() throws Exception {
            Browser minji = new Browser();
            String code = createRoom(minji, "민지");
            jakarta.servlet.http.Cookie stolen = minji.guest;
            signupAndLogin(minji, "minji", "민지");
            post(minji, "/logout", null).andExpect(status().is3xxRedirection());

            Browser replay = new Browser();
            replay.guest = stolen;
            getAs(replay, "/api/rooms/" + code).andExpect(status().isUnauthorized());
        }

        @Test
        void loggedInUserCreatesWithDisplayName() throws Exception {
            Browser b = new Browser();
            signupAndLogin(b, "junho", "준호");
            post(b, "/api/rooms", "{}").andExpect(status().isCreated())
                    .andExpect(jsonPath("$.self.nickname").value("준호"));
            assertThat(b.guest).isNull(); // 로그인 중에는 게스트 토큰을 발급하지 않는다
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM participant WHERE user_id IS NOT NULL", Integer.class)).isEqualTo(1);
        }
    }

    // ------------------------------------------------------------ T08 같은 방 두 자리 합치기

    @Nested
    class T08_Merge {
        @Test
        void mergeDuringOpenPhase() throws Exception {
            Browser device1 = new Browser(), device2 = new Browser(), junho = new Browser();
            signupAndLogin(device2, "minji", "민지");
            String code = createRoom(device1, "민지폰");              // 기기1 게스트가 방장
            post(device2, "/api/rooms/" + code + "/participants", "{}").andExpect(status().isCreated());
            join(junho, code, "준호");
            post(device1, "/api/rooms/" + code + "/start", "{}").andExpect(status().isOk());

            String pizza = menuId(device1, code, "스테이크"), chicken = menuId(device1, code, "서브웨이");
            ballot(device2, code, "{\"menus\":[{\"menuId\":\"" + chicken + "\"}]}"); // 계정 자리: 먼저
            clock.advance(Duration.ofSeconds(5));
            ballot(device1, code, "{\"menus\":[{\"menuId\":\"" + pizza + "\"}]}");   // 게스트 자리: 나중(최신)
            assertThat(json(getAs(junho, "/api/rooms/" + code)).get("submittedCount").asInt()).isEqualTo(2);

            // 준호는 아직 미제출. 기기1에서 로그인 → 게스트 자리가 계정 자리로 합쳐짐
            login(device1, "minji", "password-123");
            JsonNode afterMerge = json(getAs(junho, "/api/rooms/" + code));
            assertThat(afterMerge.get("participantCount").asInt()).isEqualTo(2);
            assertThat(afterMerge.get("submittedCount").asInt()).isEqualTo(1); // 두 표 → 한 자리
            assertThat(afterMerge.get("state").asText()).isEqualTo("SUGGEST");
            // 방장은 계정 자리로 이동
            getAs(device2, "/api/rooms/" + code).andExpect(jsonPath("$.self.host").value(true));
            getAs(device1, "/api/rooms/" + code).andExpect(jsonPath("$.self.host").value(true));
            // 마감 전에는 계정 자리에서도 표를 고칠 수 있다 (서브웨이으로 바꿨다가 다시 스테이크로)
            post(device2, "/api/rooms/" + code + "/phases/" + phaseId(device2, code) + "/ballots",
                    "{\"menus\":[{\"menuId\":\"" + chicken + "\"}]}").andExpect(status().isOk());
            post(device2, "/api/rooms/" + code + "/phases/" + phaseId(device2, code) + "/ballots",
                    "{\"menus\":[{\"menuId\":\"" + pizza + "\"}]}").andExpect(status().isOk());
            getAs(device2, "/api/rooms/" + code).andExpect(jsonPath("$.myBallot.menuIds[0]").value(pizza));

            ballot(junho, code, "{\"menus\":[]}");
            JsonNode veto = json(getAs(junho, "/api/rooms/" + code));
            assertThat(veto.get("state").asText()).isEqualTo("VETO");
            // 최신 표(스테이크)만 반영: 서브웨이은 후보에 없음
            assertThat(veto.get("candidateIds").toString()).contains(pizza).doesNotContain(chicken);
            // 비활성 표도 보관
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM ballot", Integer.class)).isEqualTo(3);
        }

        @Test
        void mergeCompletesPhaseImmediately() throws Exception {
            Browser device1 = new Browser(), device2 = new Browser(), junho = new Browser();
            signupAndLogin(device2, "minji", "민지");
            String code = createRoom(device1, "민지폰");
            post(device2, "/api/rooms/" + code + "/participants", "{}").andExpect(status().isCreated());
            join(junho, code, "준호");
            post(device1, "/api/rooms/" + code + "/start", "{}").andExpect(status().isOk());

            String pizza = menuId(device1, code, "스테이크");
            ballot(device1, code, "{\"menus\":[{\"menuId\":\"" + pizza + "\"}]}"); // 게스트 자리
            ballot(junho, code, "{\"menus\":[]}");                                    // 2/3, 계정 자리만 미제출
            login(device1, "minji", "password-123");                                  // 합치면 2/2
            assertThat(json(getAs(junho, "/api/rooms/" + code)).get("state").asText()).isEqualTo("VETO");
        }

        @Test
        void hostElsewhereIsKept() throws Exception {
            Browser junho = new Browser(), device1 = new Browser(), device2 = new Browser();
            String code = createRoom(junho, "준호");              // 준호가 방장
            join(device1, code, "민지폰");
            signupAndLogin(device2, "minji", "민지");
            post(device2, "/api/rooms/" + code + "/participants", "{}");
            login(device1, "minji", "password-123");
            getAs(junho, "/api/rooms/" + code).andExpect(jsonPath("$.self.host").value(true))
                    .andExpect(jsonPath("$.participantCount").value(2));
        }
    }
}
