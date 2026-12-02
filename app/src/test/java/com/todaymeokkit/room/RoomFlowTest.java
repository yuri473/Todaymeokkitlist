package com.todaymeokkit.room;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.todaymeokkit.domain.Actor;
import com.todaymeokkit.service.GuestService;
import com.todaymeokkit.service.RoomService;
import com.todaymeokkit.support.MySqlIntegrationTest;
import jakarta.servlet.http.Cookie;
import java.sql.Timestamp;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

/** 인수 테스트 T02–T04 (명세 §11). */
@com.todaymeokkit.support.RequiresMySql
class RoomFlowTest extends MySqlIntegrationTest {
    @Autowired ObjectMapper mapper;
    @Autowired RoomService roomService;

    // ------------------------------------------------------------ helpers

    private JsonNode json(MvcResult r) throws Exception {
        return mapper.readTree(r.getResponse().getContentAsString());
    }

    private void captureCookie(Browser b, MvcResult r) {
        for (String h : r.getResponse().getHeaders("Set-Cookie")) {
            if (h.startsWith(GuestService.COOKIE + "=")) {
                String value = h.substring(GuestService.COOKIE.length() + 1, h.indexOf(';'));
                b.guest = new Cookie(GuestService.COOKIE, value);
            }
        }
    }

    private ResultActions post(Browser b, String url, String body) throws Exception {
        var req = org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(url).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(body == null ? "" : body);
        if (b.guest != null) req.cookie(b.cookies());
        return mvc.perform(req);
    }

    private ResultActions getAs(Browser b, String url) throws Exception {
        var req = get(url);
        if (b.guest != null) req.cookie(b.cookies());
        return mvc.perform(req);
    }

    private String createRoom(Browser host, String nickname) throws Exception {
        MvcResult r = post(host, "/api/rooms", "{\"nickname\":\"" + nickname + "\"}")
                .andExpect(status().isCreated()).andReturn();
        captureCookie(host, r);
        return json(r).get("code").asText();
    }

    private ResultActions join(Browser b, String code, String nickname) throws Exception {
        ResultActions a = post(b, "/api/rooms/" + code + "/participants", "{\"nickname\":\"" + nickname + "\"}");
        captureCookie(b, a.andReturn());
        return a;
    }

    private Long guestId(Browser b) {
        return jdbc.queryForObject("SELECT p.guest_id FROM participant p ORDER BY p.id DESC LIMIT 1", Long.class);
    }

    // ------------------------------------------------------------ T02 접근 분리

    @Nested
    class T02_Access {
        @Test
        void createAsGuestIssuesHttpOnlyCookieAndHostSeat() throws Exception {
            Browser host = new Browser();
            MvcResult r = post(host, "/api/rooms", "{\"nickname\":\"민지\"}")
                    .andExpect(status().isCreated())
                    .andExpect(header().string("Location", org.hamcrest.Matchers.startsWith("/api/rooms/")))
                    .andExpect(jsonPath("$.state").value("LOBBY"))
                    .andExpect(jsonPath("$.self.host").value(true))
                    .andExpect(jsonPath("$.menus.length()").value(20))
                    .andReturn();
            String setCookie = r.getResponse().getHeader("Set-Cookie");
            assertThat(setCookie).contains("HttpOnly").contains("SameSite=Lax");
            // DB에는 원문이 아니라 32바이트 해시만 저장
            assertThat(jdbc.queryForObject("SELECT LENGTH(token_hash) FROM guest_identity", Integer.class)).isEqualTo(32);
        }

        @Test
        void outsiderCannotReadRoom() throws Exception {
            String code = createRoom(new Browser(), "민지");
            getAs(new Browser(), "/api/rooms/" + code)
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.error.code").value("PARTICIPATION_REQUIRED"));
        }

        @Test
        void writeWithoutCsrfIsRejectedAsJson() throws Exception {
            mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/rooms")
                            .contentType(MediaType.APPLICATION_JSON).content("{\"nickname\":\"민지\"}"))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));
        }

        @Test
        void invalidCodeIsNotFound() throws Exception {
            getAs(new Browser(), "/api/rooms/NOTAREALCODE").andExpect(status().isNotFound());
            mvc.perform(get("/join/ZZZZZZZZZZZZZZZZ")).andExpect(status().isNotFound());
        }

        @Test
        void closedRoomShowsOnlyNoticeToOutsiders() throws Exception {
            Browser host = new Browser();
            String code = createRoom(host, "민지");
            jdbc.update("UPDATE battle_room SET state='CLOSED' WHERE code=?", code);

            mvc.perform(get("/join/" + code))
                    .andExpect(status().isOk())
                    .andExpect(view().name("rooms/notice"))
                    .andExpect(model().attribute("noticeKey", "notice.closed"));
            join(new Browser(), code, "준호").andExpect(jsonPath("$.error.code").value("ROOM_CLOSED"));
            // 당시 참여자는 계속 조회 가능
            getAs(host, "/api/rooms/" + code).andExpect(status().isOk());
        }

        @Test
        void invalidNicknameIsRejected() throws Exception {
            post(new Browser(), "/api/rooms", "{\"nickname\":\"a\"}").andExpect(status().isBadRequest());
            post(new Browser(), "/api/rooms", "{\"nickname\":\"ab\\u0007c\"}").andExpect(status().isBadRequest());
            post(new Browser(), "/api/rooms", "{\"nickname\":\"" + "가".repeat(21) + "\"}")
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error.fields.nickname").exists());
        }

        @Test
        void htmlFlowCreatesRoomAndRedirects() throws Exception {
            MvcResult r = mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/rooms")
                            .with(csrf()).param("nickname", "민지"))
                    .andExpect(status().is3xxRedirection()).andReturn();
            assertThat(r.getResponse().getRedirectedUrl()).startsWith("/rooms/");
        }
    }

    // ------------------------------------------------------------ T03 인원·시작

    @Nested
    class T03_Membership {
        @Test
        void cannotStartAlone() throws Exception {
            Browser host = new Browser();
            String code = createRoom(host, "민지");
            post(host, "/api/rooms/" + code + "/start", "{}")
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.error.code").value("NOT_ENOUGH_MEMBERS"));
        }

        @Test
        void maxTwelveMembers() throws Exception {
            String code = createRoom(new Browser(), "방장");
            for (int i = 2; i <= 12; i++) {
                join(new Browser(), code, "친구" + i).andExpect(status().isCreated());
            }
            join(new Browser(), code, "열셋째").andExpect(status().isConflict())
                    .andExpect(jsonPath("$.error.code").value("ROOM_FULL"));
        }

        @Test
        void afterStartNewJoinBlockedButReconnectWorks() throws Exception {
            Browser host = new Browser();
            Browser jun = new Browser();
            String code = createRoom(host, "민지");
            join(jun, code, "준호").andExpect(status().isCreated());

            post(jun, "/api/rooms/" + code + "/start", "{}").andExpect(status().isForbidden());
            post(host, "/api/rooms/" + code + "/start", "{}")
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.state").value("SUGGEST"))
                    .andExpect(jsonPath("$.phaseId").isNotEmpty());

            join(new Browser(), code, "늦은친구").andExpect(status().isConflict())
                    .andExpect(jsonPath("$.error.code").value("ROOM_ALREADY_STARTED"));
            // 같은 게스트 재접속은 기존 자리 200
            join(jun, code, "준호").andExpect(status().isOk()).andExpect(jsonPath("$.self.nickname").value("준호"));
            // 중복 시작은 409
            post(host, "/api/rooms/" + code + "/start", "{}").andExpect(status().isConflict());
        }

        @Test
        void staleStateVersionIsRejected() throws Exception {
            Browser host = new Browser();
            String code = createRoom(host, "민지");
            join(new Browser(), code, "준호");
            post(host, "/api/rooms/" + code + "/start", "{\"stateVersion\":0}")
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.error.code").value("STATE_CHANGED"));
        }

        @Test
        void pollingAndHeartbeatDoNotExtendActivity() throws Exception {
            Browser host = new Browser();
            String code = createRoom(host, "민지");
            Timestamp before = jdbc.queryForObject("SELECT last_activity_at FROM battle_room", Timestamp.class);
            clock.advance(Duration.ofMinutes(10));
            getAs(host, "/api/rooms/" + code).andExpect(status().isOk());
            post(host, "/api/rooms/" + code + "/heartbeat", null).andExpect(status().isNoContent());
            assertThat(jdbc.queryForObject("SELECT last_activity_at FROM battle_room", Timestamp.class)).isEqualTo(before);
        }

        @Test
        void activeRoomsListedForContinue() throws Exception {
            Browser host = new Browser();
            String code = createRoom(host, "민지");
            getAs(host, "/api/rooms/active")
                    .andExpect(jsonPath("$[0].code").value(code))
                    .andExpect(jsonPath("$[0].host").value(true));
            getAs(new Browser(), "/api/rooms/active").andExpect(jsonPath("$.length()").value(0));
        }
    }

    // ------------------------------------------------------------ T04 방장 넘겨받기

    @Nested
    class T04_HostClaim {
        @Test
        void earliestOnlineMemberTakesOverAfter120s() throws Exception {
            Browser host = new Browser(), b = new Browser(), c = new Browser();
            String code = createRoom(host, "민지");
            clock.advance(Duration.ofSeconds(1));
            join(b, code, "준호");
            clock.advance(Duration.ofSeconds(1));
            join(c, code, "수아");

            // 방장이 아직 접속 중이면 거절
            post(b, "/api/rooms/" + code + "/host-claims", null).andExpect(status().isConflict());

            // 방장만 끊기고 b, c는 heartbeat 유지
            clock.advance(Duration.ofSeconds(119));
            post(b, "/api/rooms/" + code + "/heartbeat", null);
            post(c, "/api/rooms/" + code + "/heartbeat", null);
            getAs(b, "/api/rooms/" + code).andExpect(jsonPath("$.self.canClaimHost").value(true));
            getAs(c, "/api/rooms/" + code).andExpect(jsonPath("$.self.canClaimHost").value(false));

            post(c, "/api/rooms/" + code + "/host-claims", null).andExpect(status().isConflict())
                    .andExpect(jsonPath("$.error.code").value("HOST_CLAIM_NOT_ALLOWED"));
            post(b, "/api/rooms/" + code + "/host-claims", null).andExpect(status().isOk())
                    .andExpect(jsonPath("$.self.host").value(true));

            // 기존 방장은 돌아와도 일반 참여자
            post(host, "/api/rooms/" + code + "/heartbeat", null);
            getAs(host, "/api/rooms/" + code)
                    .andExpect(jsonPath("$.self.host").value(false))
                    .andExpect(jsonPath("$.self.canClaimHost").value(false));
        }

        @Test
        void hostWhoKeepsHeartbeatingCannotBeReplaced() throws Exception {
            Browser host = new Browser(), b = new Browser();
            String code = createRoom(host, "민지");
            join(b, code, "준호");
            for (int i = 0; i < 10; i++) {
                clock.advance(Duration.ofSeconds(15));
                post(host, "/api/rooms/" + code + "/heartbeat", null);
                post(b, "/api/rooms/" + code + "/heartbeat", null);
            }
            post(b, "/api/rooms/" + code + "/host-claims", null).andExpect(status().isConflict());
        }

        @Test
        void awayEarlierMemberIsSkipped() throws Exception {
            Browser host = new Browser(), b = new Browser(), c = new Browser();
            String code = createRoom(host, "민지");
            clock.advance(Duration.ofSeconds(1));
            join(b, code, "준호");          // b는 먼저 들어왔지만 이후 접속 끊김
            clock.advance(Duration.ofSeconds(1));
            join(c, code, "수아");
            clock.advance(Duration.ofSeconds(125));
            post(c, "/api/rooms/" + code + "/heartbeat", null);
            post(c, "/api/rooms/" + code + "/host-claims", null).andExpect(status().isOk())
                    .andExpect(jsonPath("$.self.host").value(true));
        }

        @Test
        void simultaneousClaimsGrantExactlyOne() throws Exception {
            Browser host = new Browser(), b = new Browser(), c = new Browser();
            String code = createRoom(host, "민지");
            clock.advance(Duration.ofSeconds(1));
            join(b, code, "준호");
            Long bGuest = guestId(b);
            clock.advance(Duration.ofSeconds(1));
            join(c, code, "수아");
            Long cGuest = guestId(c);
            clock.advance(Duration.ofSeconds(125));
            // 실제 화면처럼 두 사람 모두 heartbeat 중(접속 중), 방장만 끊김
            post(b, "/api/rooms/" + code + "/heartbeat", null).andExpect(status().isNoContent());
            post(c, "/api/rooms/" + code + "/heartbeat", null).andExpect(status().isNoContent());

            // 두 명이 동시에 넘겨받기: 서로 다른 DB 연결에서 실행
            ExecutorService pool = Executors.newFixedThreadPool(2);
            CountDownLatch go = new CountDownLatch(1);
            List<Future<Boolean>> results = new ArrayList<>();
            for (Long g : List.of(cGuest, bGuest)) {
                results.add(pool.submit(() -> {
                    go.await();
                    try {
                        roomService.claimHost(Actor.guest(g), code);
                        return true;
                    } catch (com.todaymeokkit.api.ApiException e) {
                        return false; // 정상적인 거절(HOST_CLAIM_NOT_ALLOWED)
                    }
                }));
            }
            go.countDown();
            boolean cWon = results.get(0).get(10, TimeUnit.SECONDS);
            boolean bWon = results.get(1).get(10, TimeUnit.SECONDS);
            pool.shutdown();

            assertThat(bWon).isTrue();   // 입장이 더 빠른 b만 승인
            assertThat(cWon).isFalse();
            Long hostGuest = jdbc.queryForObject(
                    "SELECT p.guest_id FROM battle_room r JOIN participant p ON p.id = r.host_participant_id", Long.class);
            assertThat(hostGuest).isEqualTo(bGuest);
        }
    }
}
