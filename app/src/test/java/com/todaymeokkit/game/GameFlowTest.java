package com.todaymeokkit.game;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.todaymeokkit.domain.Actor;
import com.todaymeokkit.service.GameService;
import com.todaymeokkit.support.MySqlIntegrationTest;
import com.todaymeokkit.support.RequiresMySql;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;

/** 인수 테스트 T10–T12 (명세 §6, §11). 난수는 ScriptedRandom으로 고정한다. */
@RequiresMySql
class GameFlowTest extends MySqlIntegrationTest {
    static final int ROULETTE = 0, PINBALL = 1, LADDER = 2, FIVE = 3; // GameType 순서

    @Autowired GameService games;
    @Autowired com.todaymeokkit.service.RoomAccess access;
    @Autowired org.springframework.transaction.support.TransactionTemplate transactions;

    private record Room(String code, List<Browser> people, Map<String, String> menu) {
        Browser host() { return people.get(0); }
        Browser p(int i) { return people.get(i); }
        String id(String name) { return menu.get(name); }
    }

    private JsonNode view(Room r, Browser b) throws Exception {
        return json(getAs(b, "/api/rooms/" + r.code()).andExpect(status().isOk()));
    }

    private ResultActions api(Room r, Browser b, String path, String body) throws Exception {
        return post(b, "/api/rooms/" + r.code() + path, body);
    }

    private void ballot(Room r, Browser b, String body) throws Exception {
        api(r, b, "/phases/" + view(r, b).get("phaseId").asText() + "/ballots", body).andExpect(status().is2xxSuccessful());
    }

    /** n명이 스테이크·서브웨이·김치찌개을 제안하고 아무것도 빼지 않아 CHOOSE까지 간다. */
    private Room toChoose(int n) throws Exception {
        List<Browser> people = new ArrayList<>();
        people.add(new Browser());
        String code = createRoom(people.get(0), "방장");
        for (int i = 1; i < n; i++) {
            Browser b = new Browser();
            join(b, code, "친구" + i).andExpect(status().isCreated());
            people.add(b);
        }
        api(new Room(code, people, Map.of()), people.get(0), "/start", "{}").andExpect(status().isOk());
        Map<String, String> menu = new HashMap<>();
        for (JsonNode m : json(getAs(people.get(0), "/api/rooms/" + code)).get("menus")) {
            menu.put(m.get("name").asText(), m.get("id").asText());
        }
        Room r = new Room(code, people, menu);
        ballot(r, r.p(0), "{\"menus\":[{\"menuId\":\"" + r.id("스테이크") + "\"},{\"menuId\":\"" + r.id("서브웨이") + "\"},{\"menuId\":\"" + r.id("김치찌개") + "\"}]}");
        for (int i = 1; i < n; i++) ballot(r, r.p(i), "{\"menus\":[]}");
        for (int i = 0; i < n; i++) ballot(r, r.p(i), "{\"vetoes\":[]}");
        assertThat(view(r, r.host()).get("state").asText()).isEqualTo("CHOOSE");
        return r;
    }

    private Room toSupport(int n) throws Exception {
        Room r = toChoose(n);
        // 과거 저장된 게임의 회귀를 위해 기존 서비스 진입점으로 테스트 상태를 구성한다.
        List<Long> candidates = new ArrayList<>();
        for (JsonNode id : view(r, r.host()).get("candidateIds")) candidates.add(id.asLong());
        transactions.executeWithoutResult(status -> games.openSupport(access.lock(r.code()), candidates, "GAME", clock.instant()));
        assertThat(view(r, r.host()).get("state").asText()).isEqualTo("SUPPORT");
        return r;
    }

    private void support(Room r, int person, String menuName) throws Exception {
        api(r, r.p(person), "/game/support", "{\"menuId\":\"" + r.id(menuName) + "\"}").andExpect(status().is2xxSuccessful());
    }

    private Map<String, Integer> wheel(JsonNode v) {
        Map<String, Integer> out = new LinkedHashMap<>();
        for (JsonNode s : v.get("game").get("reveal").get("wheel")) out.put(s.get("menuId").asText(), s.get("weight").asInt());
        return out;
    }

    // ------------------------------------------------------------ T10 응원·배정 공개 시점

    @Nested
    class T10_Support {
        @Test
        void typeAndCountsHiddenUntilSupportCloses() throws Exception {
            Room r = toSupport(3);
            random.script(ROULETTE, 0);
            support(r, 0, "스테이크");
            JsonNode during = view(r, r.p(1));
            assertThat(during.get("game").get("type").isNull()).isTrue();
            assertThat(during.get("game").get("supports").isNull()).isTrue();
            assertThat(during.get("game").get("supporterCount").asInt()).isEqualTo(1);
            assertThat(during.get("game").get("reveal").isNull()).isTrue();
            // 첫 응원이 확정: 다른 메뉴로 바꾸면 409, 같은 메뉴는 200
            api(r, r.p(0), "/game/support", "{\"menuId\":\"" + r.id("서브웨이") + "\"}").andExpect(status().isConflict());
            api(r, r.p(0), "/game/support", "{\"menuId\":\"" + r.id("스테이크") + "\"}").andExpect(status().isOk());
            // 후보가 아닌 메뉴
            api(r, r.p(1), "/game/support", "{\"menuId\":\"" + r.id("마라탕") + "\"}").andExpect(status().isBadRequest());

            support(r, 1, "스테이크");
            support(r, 2, "서브웨이"); // 전원 응원 → 즉시 배정
            JsonNode after = view(r, r.p(1));
            assertThat(after.get("state").asText()).isEqualTo("GAME_REVEAL");
            assertThat(after.get("game").get("type").asText()).isEqualTo("ROULETTE");
            assertThat(after.get("game").get("supports").get(r.id("스테이크")).asInt()).isEqualTo(2);
        }

        @Test
        void majorityTieGoesToGameAndRecordsMethod() throws Exception {
            Room r = toChoose(2);
            api(r, r.host(), "/method", "{\"method\":\"MAJORITY\"}");
            ballot(r, r.p(0), "{\"menuId\":\"" + r.id("스테이크") + "\"}");
            ballot(r, r.p(1), "{\"menuId\":\"" + r.id("서브웨이") + "\"}");
            JsonNode v = view(r, r.host());
            assertThat(v.get("state").asText()).isEqualTo("CHOOSE");
            assertThat(v.get("candidateIds").size()).isEqualTo(2);

            random.script(0);
            api(r, r.host(), "/method", "{\"method\":\"GAME\"}").andExpect(status().isOk());
            JsonNode revealed = view(r, r.host());
            assertThat(revealed.get("state").asText()).isEqualTo("GAME_REVEAL");
            assertThat(wheel(revealed).values()).containsOnly(1); // 0응원 → 균등
            clock.advance(Duration.ofSeconds(5));
            getAs(r.host(), "/api/rooms/" + r.code())
                    .andExpect(jsonPath("$.state").value("CLOSED"))
                    .andExpect(jsonPath("$.decision.method").value("MAJORITY_TIE_GAME"));
        }
    }

    // ------------------------------------------------------------ T11 운 게임 가중치·사다리

    @Nested
    class T11_LuckGames {
        /** 4명: 스테이크 3, 서브웨이 1, 김치찌개 0 응원 */
        private Room supported(int type, int... picks) throws Exception {
            Room r = toSupport(4);
            random.script(type);
            random.script(picks);
            support(r, 0, "스테이크");
            support(r, 1, "스테이크");
            support(r, 2, "스테이크");
            support(r, 3, "서브웨이");
            return r;
        }

        @Test
        void rouletteWeightsAreProportionalAndZeroSupportExcluded() throws Exception {
            Room r = supported(ROULETTE, 2); // 0..2 → 스테이크(가중 3), 3 → 서브웨이
            JsonNode v = view(r, r.host());
            assertThat(wheel(v)).containsExactly(Map.entry(r.id("스테이크"), 3), Map.entry(r.id("서브웨이"), 1));
            assertThat(v.get("game").get("reveal").get("winnerId").asText()).isEqualTo(r.id("스테이크"));

            Room r2;
            cleanDatabase();
            r2 = supported(PINBALL, 3);
            assertThat(view(r2, r2.host()).get("game").get("reveal").get("winnerId").asText()).isEqualTo(r2.id("서브웨이"));
        }

        @Test
        void sameResultOnRetryAndRefresh() throws Exception {
            Room r = supported(ROULETTE, 1);
            String first = view(r, r.p(1)).get("game").get("reveal").toString();
            for (int i = 0; i < 3; i++) assertThat(view(r, r.p(i)).get("game").get("reveal").toString()).isEqualTo(first);
            // 이미 마감된 응원 재시도도 결과를 바꾸지 않는다
            api(r, r.p(0), "/game/support", "{\"menuId\":\"" + r.id("스테이크") + "\"}").andExpect(status().isConflict());
            assertThat(view(r, r.p(2)).get("game").get("reveal").toString()).isEqualTo(first);
        }

        @Test
        void ladderHiddenUntilPickThenConsistentPath() throws Exception {
            Room r = supported(LADDER);
            JsonNode pick = view(r, r.p(1));
            assertThat(pick.get("state").asText()).isEqualTo("LADDER_PICK");
            JsonNode ladder = pick.get("game").get("ladder");
            assertThat(ladder.get("slots").asInt()).isEqualTo(4); // 응원자 수만큼
            assertThat(ladder.get("rungs").isNull()).isTrue();     // 번호만 공개
            assertThat(ladder.get("bottoms").isNull()).isTrue();
            assertThat(pick.get("game").get("reveal").isNull()).isTrue();

            api(r, r.p(1), "/game/ladder-pick", "{\"slot\":1}").andExpect(status().isForbidden());
            api(r, r.host(), "/game/ladder-pick", "{\"slot\":5}").andExpect(status().isBadRequest());
            api(r, r.host(), "/game/ladder-pick", "{\"slot\":2}").andExpect(jsonPath("$.state").value("GAME_REVEAL"));

            JsonNode done = view(r, r.p(3)).get("game");
            JsonNode l = done.get("ladder");
            assertThat(l.get("start").asInt()).isEqualTo(1);
            // 경로를 직접 따라가 도착 위치와 승자가 일치하는지
            Set<String> rungs = new HashSet<>();
            l.get("rungs").forEach(x -> rungs.add(x.get(0).asInt() + ":" + x.get(1).asInt()));
            int pos = 1;
            for (int level = 0; level < l.get("levels").asInt(); level++) {
                if (rungs.contains(level + ":" + pos)) pos++;
                else if (rungs.contains(level + ":" + (pos - 1))) pos--;
            }
            assertThat(l.get("end").asInt()).isEqualTo(pos);
            assertThat(done.get("reveal").get("winnerId").asText()).isEqualTo(l.get("bottoms").get(pos).asText());
            List<String> bottoms = new ArrayList<>();
            l.get("bottoms").forEach(b -> bottoms.add(b.asText()));
            assertThat(bottoms).containsExactlyInAnyOrder(r.id("스테이크"), r.id("스테이크"), r.id("스테이크"), r.id("서브웨이"));
        }

        @Test
        void ladderTimeoutAndSimultaneousPicksGiveOneResult() throws Exception {
            Room r = supported(LADDER);
            Long hostGuest = jdbc.queryForObject("SELECT guest_id FROM participant WHERE nickname='방장'", Long.class);
            ExecutorService pool = Executors.newFixedThreadPool(2);
            CountDownLatch go = new CountDownLatch(1);
            List<Future<Boolean>> fs = new ArrayList<>();
            for (int slot : new int[]{1, 3}) {
                fs.add(pool.submit(() -> {
                    go.await();
                    try { games.ladderPick(Actor.guest(hostGuest), r.code(), slot); return true; }
                    catch (RuntimeException e) { return false; }
                }));
            }
            go.countDown();
            int ok = 0;
            for (Future<Boolean> f : fs) if (f.get(10, TimeUnit.SECONDS)) ok++;
            pool.shutdown();
            assertThat(ok).isEqualTo(1);

            cleanDatabase();
            Room t = supported(LADDER);
            clock.advance(Duration.ofSeconds(21)); // 방장이 고르지 않으면 서버가 균등 선택
            JsonNode v = view(t, t.p(2));
            assertThat(v.get("state").asText()).isEqualTo("GAME_REVEAL");
            assertThat(v.get("game").get("ladder").get("start").isNull()).isFalse();
        }

        @Test
        void revealThenClosedWithDecision() throws Exception {
            Room r = supported(ROULETTE, 0);
            clock.advance(Duration.ofMillis(3900));
            assertThat(view(r, r.host()).get("state").asText()).isEqualTo("GAME_REVEAL");
            clock.advance(Duration.ofMillis(200));
            getAs(r.host(), "/api/rooms/" + r.code())
                    .andExpect(jsonPath("$.state").value("CLOSED"))
                    .andExpect(jsonPath("$.decision.name").value("스테이크"))
                    .andExpect(jsonPath("$.decision.method").value("GAME"));
            getAs(r.p(3), "/api/rooms/" + r.code() + "/result")
                    .andExpect(jsonPath("$.game.type").value("ROULETTE"))
                    .andExpect(jsonPath("$.game.supports[?(@.name=='스테이크')].count").value(org.hamcrest.Matchers.contains(3)));
        }
    }

    // ------------------------------------------------------------ T12 5초 맞추기

    @Nested
    class T12_FiveSeconds {
        /** 4명: 0,1 → 스테이크, 2 → 서브웨이, 3 → 응원 안 함 */
        private Room toReady() throws Exception {
            Room r = toSupport(4);
            random.script(FIVE);
            support(r, 0, "스테이크");
            support(r, 1, "스테이크");
            support(r, 2, "서브웨이");
            clock.advance(Duration.ofSeconds(21));
            assertThat(view(r, r.host()).get("state").asText()).isEqualTo("SKILL_READY");
            return r;
        }

        private ResultActions record(Room r, int person, int ms) throws Exception {
            return api(r, r.p(person), "/game/records", "{\"elapsedMs\":" + ms + "}");
        }

        private void readyAll(Room r) throws Exception {
            api(r, r.p(3), "/game/ready", null).andExpect(status().isForbidden()); // 응원 안 한 사람
            for (int i = 0; i < 3; i++) api(r, r.p(i), "/game/ready", null).andExpect(status().isOk());
        }

        @Test
        void teamAverageDecidesAndNetworkDelayIsNotCounted() throws Exception {
            Room r = toReady();
            readyAll(r);
            JsonNode play = view(r, r.p(0));
            assertThat(play.get("state").asText()).isEqualTo("SKILL_PLAY");
            assertThat(play.get("game").get("startAt").asText()).isEqualTo(clock.instant().plusSeconds(5).toString());
            assertThat(play.get("game").get("canPlay").asBoolean()).isTrue();

            record(r, 0, 4900).andExpect(status().isConflict()); // 예정 시각 전
            clock.advance(Duration.ofSeconds(5));
            record(r, 3, 5000).andExpect(status().isForbidden());  // 참가자 아님
            record(r, 0, 10001).andExpect(status().isBadRequest());
            // 서버 도착이 늦어도(네트워크) 기록은 기기에서 잰 elapsedMs만 사용
            clock.advance(Duration.ofSeconds(9));
            record(r, 0, 4900).andExpect(status().isCreated());   // 오차 100
            record(r, 0, 5000).andExpect(status().isConflict());  // 중복
            record(r, 1, 5300).andExpect(status().isCreated());   // 오차 300 → 스테이크 평균 200
            assertThat(view(r, r.p(2)).get("game").get("reveal").isNull()).isTrue(); // 마감 전 점수 비공개
            record(r, 2, 5150).andExpect(status().isCreated());   // 서브웨이 150 → 전원 기록 즉시 집계

            JsonNode v = view(r, r.p(3));
            assertThat(v.get("state").asText()).isEqualTo("GAME_REVEAL");
            JsonNode reveal = v.get("game").get("reveal");
            assertThat(reveal.get("winnerId").asText()).isEqualTo(r.id("서브웨이"));
            assertThat(reveal.get("via").asText()).isEqualTo("FIVE_SECONDS");
            assertThat(reveal.get("five").get("outcome").asText()).isEqualTo("WIN");
            JsonNode pizza = reveal.get("five").get("teams").get(0);
            assertThat(pizza.get("avgErrorMs").asLong()).isEqualTo(200);
            assertThat(pizza.get("validCount").asInt()).isEqualTo(2);
            assertThat(pizza.get("players").get(0).get("nickname").asText()).isEqualTo("방장");
        }

        @Test
        void integerComparisonNotRoundedDisplay() throws Exception {
            Room r = toReady();
            readyAll(r);
            clock.advance(Duration.ofSeconds(6));
            record(r, 0, 5001); // 스테이크 오차 1
            record(r, 1, 5002); // 스테이크 오차 2 → 평균 1.5 (표시 2)
            record(r, 2, 4998); // 서브웨이 오차 2 → 평균 2
            JsonNode reveal = view(r, r.host()).get("game").get("reveal");
            assertThat(reveal.get("winnerId").asText()).isEqualTo(r.id("스테이크"));
            assertThat(reveal.get("five").get("teams").get(0).get("avgErrorMs").asLong()).isEqualTo(2);
        }

        @Test
        void onlyOneValidTeamWinsAtDeadline() throws Exception {
            Room r = toReady();
            readyAll(r);
            clock.advance(Duration.ofSeconds(7));
            record(r, 2, 9000).andExpect(status().isCreated()); // 서브웨이만 기록(오차 4000)
            clock.advance(Duration.ofSeconds(11));              // 최종 기한(5+10+2) 경과
            JsonNode reveal = view(r, r.host()).get("game").get("reveal");
            assertThat(reveal.get("winnerId").asText()).isEqualTo(r.id("서브웨이"));
            JsonNode pizza = reveal.get("five").get("teams").get(0);
            assertThat(pizza.get("validCount").asInt()).isZero();
            assertThat(pizza.get("avgErrorMs").isNull()).isTrue();
            // 기한 뒤 늦은 기록은 거절
            record(r, 0, 5000).andExpect(status().isConflict());
        }

        @Test
        void tieUsesRouletteAmongTiedOnly() throws Exception {
            Room r = toReady();
            readyAll(r);
            clock.advance(Duration.ofSeconds(6));
            random.script(1); // 공동 1위 [스테이크, 서브웨이] 중 두 번째
            record(r, 0, 5100);
            record(r, 1, 4900); // 스테이크 평균 100
            record(r, 2, 5100); // 서브웨이 100
            JsonNode reveal = view(r, r.host()).get("game").get("reveal");
            assertThat(reveal.get("via").asText()).isEqualTo("ROULETTE");
            assertThat(reveal.get("five").get("outcome").asText()).isEqualTo("TIE_ROULETTE");
            assertThat(wheel(view(r, r.host())).keySet()).containsExactly(r.id("스테이크"), r.id("서브웨이"));
            assertThat(reveal.get("winnerId").asText()).isEqualTo(r.id("서브웨이"));
        }

        @Test
        void noRecordsUsesAllCandidates() throws Exception {
            Room r = toReady();
            readyAll(r);
            clock.advance(Duration.ofSeconds(18));
            JsonNode v = view(r, r.host());
            assertThat(v.get("game").get("reveal").get("five").get("outcome").asText()).isEqualTo("NO_RECORD_ROULETTE");
            assertThat(wheel(v)).hasSize(3); // 게임 시작 후보 전체(김치찌개 포함)
        }

        @Test
        void hostStartsWithReadyOnlyOrFallsBack() throws Exception {
            Room r = toReady();
            api(r, r.host(), "/game/start-ready", null).andExpect(status().isConflict()); // 준비 0명
            api(r, r.p(1), "/game/ready", null);
            api(r, r.p(1), "/game/fallback", null).andExpect(status().isForbidden());
            api(r, r.host(), "/game/fallback", null).andExpect(status().isConflict());  // 준비자 있음
            api(r, r.host(), "/game/start-ready", null).andExpect(jsonPath("$.state").value("SKILL_PLAY"));
            // 준비하지 않은 방장은 플레이 슬롯이 없다
            assertThat(view(r, r.host()).get("game").get("canPlay").asBoolean()).isFalse();
            assertThat(view(r, r.p(1)).get("game").get("playerCount").asInt()).isEqualTo(1);

            cleanDatabase();
            Room f = toReady();
            api(f, f.host(), "/game/fallback", null).andExpect(jsonPath("$.state").value("GAME_REVEAL"));
            assertThat(view(f, f.host()).get("game").get("reveal").get("five").get("outcome").asText()).isEqualTo("HOST_FALLBACK");
        }

        @Test
        void noSupportersGoesStraightToRoulette() throws Exception {
            Room r = toSupport(2);
            random.script(FIVE);
            clock.advance(Duration.ofSeconds(21));
            JsonNode v = view(r, r.host());
            assertThat(v.get("state").asText()).isEqualTo("GAME_REVEAL");
            assertThat(v.get("game").get("reveal").get("five").get("outcome").asText()).isEqualTo("NO_SUPPORT_ROULETTE");
        }
    }
}
