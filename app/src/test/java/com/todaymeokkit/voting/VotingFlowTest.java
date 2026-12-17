package com.todaymeokkit.voting;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.todaymeokkit.domain.Actor;
import com.todaymeokkit.service.BallotInput;
import com.todaymeokkit.service.VotingService;
import com.todaymeokkit.support.MySqlIntegrationTest;
import com.todaymeokkit.support.RequiresMySql;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;

/** 인수 테스트 T05–T07, T09, 다수결 (명세 §11). */
@RequiresMySql
class VotingFlowTest extends MySqlIntegrationTest {
    @Autowired VotingService voting;

    // ------------------------------------------------------------ helpers

    /** 방장 + n-1명 입장 후 시작. browsers[0]이 방장. */
    private record Room(String code, List<Browser> people) {
        Browser host() { return people.get(0); }
        Browser p(int i) { return people.get(i); }
    }

    private Room started(int n) throws Exception {
        List<Browser> people = new ArrayList<>();
        Browser host = new Browser();
        people.add(host);
        String code = createRoom(host, "방장");
        for (int i = 1; i < n; i++) {
            Browser b = new Browser();
            join(b, code, "친구" + i).andExpect(status().isCreated());
            people.add(b);
        }
        post(host, "/api/rooms/" + code + "/start", "{}").andExpect(status().isOk());
        return new Room(code, people);
    }

    private JsonNode view(Room r, Browser b) throws Exception {
        return json(getAs(b, "/api/rooms/" + r.code()).andExpect(status().isOk()));
    }

    private String phaseId(Room r) throws Exception {
        return view(r, r.host()).get("phaseId").asText();
    }

    private String menuId(Room r, String name) throws Exception {
        for (JsonNode m : view(r, r.host()).get("menus")) {
            if (m.get("name").asText().equals(name)) return m.get("id").asText();
        }
        throw new AssertionError("no menu " + name);
    }

    private ResultActions ballot(Room r, Browser b, String body) throws Exception {
        return post(b, "/api/rooms/" + r.code() + "/phases/" + phaseId(r) + "/ballots", body);
    }

    private String ids(String... menuIds) {
        StringJoiner j = new StringJoiner(",", "{\"menus\":[", "]}");
        for (String id : menuIds) j.add("{\"menuId\":\"" + id + "\"}");
        return j.toString();
    }

    private String vetoes(String... pairs) { // id, reason, id, reason ...
        StringJoiner j = new StringJoiner(",", "{\"vetoes\":[", "]}");
        for (int i = 0; i < pairs.length; i += 2) {
            j.add("{\"menuId\":\"" + pairs[i] + "\",\"reason\":\"" + pairs[i + 1] + "\"}");
        }
        return j.toString();
    }

    private List<String> texts(JsonNode array) {
        List<String> out = new ArrayList<>();
        array.forEach(n -> out.add(n.asText()));
        return out;
    }

    /** 1차를 끝내서 VETO로 보낸다. 각자 준 메뉴를 제안. */
    private Room toVeto(int n, String... suggestNames) throws Exception {
        Room r = started(n);
        for (int i = 0; i < n; i++) {
            String body = i < suggestNames.length ? ids(menuId(r, suggestNames[i])) : ids();
            ballot(r, r.p(i), body).andExpect(status().isCreated());
        }
        assertThat(view(r, r.host()).get("state").asText()).isEqualTo("VETO");
        return r;
    }

    // ------------------------------------------------------------ T05 1차 제안

    @Nested
    class T05_Suggest {
        @Test
        void unionOfSuggestionsBecomesVetoCandidates() throws Exception {
            Room r = started(3);
            String pizza = menuId(r, "스테이크"), chicken = menuId(r, "서브웨이"), ramen = menuId(r, "김치찌개");
            ballot(r, r.p(0), ids(pizza, chicken)).andExpect(status().isCreated());
            ballot(r, r.p(1), ids(chicken, ramen)).andExpect(status().isCreated())
                    .andExpect(jsonPath("$.submittedCount").value(2))
                    .andExpect(jsonPath("$.state").value("SUGGEST"));
            ballot(r, r.p(2), ids()).andExpect(status().isCreated()) // 0개 확정도 유효
                    .andExpect(jsonPath("$.state").value("VETO"));

            JsonNode v = view(r, r.p(2));
            // 방 메뉴 순서(김치찌개 3, 스테이크 39, 서브웨이 58: 그리드 칸 순서)
            assertThat(texts(v.get("candidateIds"))).containsExactly(ramen, pizza, chicken);
            assertThat(v.get("submittedCount").asInt()).isZero();
        }

        @Test
        void limitsAndOwnership() throws Exception {
            Room r = started(2);
            String a = menuId(r, "스테이크"), b = menuId(r, "서브웨이"), c = menuId(r, "김치찌개"), d = menuId(r, "삼겹살");
            ballot(r, r.p(0), ids(a, b, c, d)).andExpect(status().isBadRequest());
            ballot(r, r.p(0), ids(a, a)).andExpect(status().isBadRequest());

            Browser other = new Browser();
            String otherCode = createRoom(other, "다른방");
            String foreign = json(getAs(other, "/api/rooms/" + otherCode)).get("menus").get(0).get("id").asText();
            ballot(r, r.p(0), ids(foreign)).andExpect(status().isBadRequest());
        }

        @Test
        void sameRetryOkChangedRetryRevises() throws Exception {
            Room r = started(3);
            String a = menuId(r, "스테이크"), b = menuId(r, "서브웨이");
            ballot(r, r.p(0), ids(a, b)).andExpect(status().isCreated());
            ballot(r, r.p(0), ids(b, a)).andExpect(status().isOk()); // 순서만 다름 = 같은 표
            ballot(r, r.p(0), ids(a)).andExpect(status().isOk());
            getAs(r.p(0), "/api/rooms/" + r.code())
                    .andExpect(jsonPath("$.self.submitted").value(true))
                    .andExpect(jsonPath("$.myBallot.menuIds.length()").value(1));
            // 다른 사람에게는 내 표 내용이 보이지 않는다
            getAs(r.p(1), "/api/rooms/" + r.code())
                    .andExpect(jsonPath("$.myBallot").doesNotExist())
                    .andExpect(jsonPath("$.members[0].submitted").value(true));
        }

        @Test
        void aliasMergesButModifierStaysSeparate() throws Exception {
            // 돈가스 계열(고정)의 그리드 카드는 돈가스 또는 치즈돈가스다(가중 추첨). 둘 중 카드가 아닌 쪽만 새로 생긴다.
            Room r = started(2);
            int before = view(r, r.host()).get("menus").size();
            ballot(r, r.p(0), "{\"menus\":[{\"customName\":\"돈까스\"},{\"customName\":\"치즈돈가스\",\"category\":\"JAPANESE\"}]}")
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.myBallot.menuIds.length()").value(2));
            JsonNode v = view(r, r.host());
            assertThat(v.get("menus").size()).isEqualTo(before + 1); // 별칭 돈까스는 돈가스로 합쳐진다
            List<String> names = new ArrayList<>();
            v.get("menus").forEach(m -> names.add(m.get("name").asText()));
            assertThat(names).contains("돈가스", "치즈돈가스").doesNotContain("돈까스");
            String donkatsu = menuId(r, "돈가스");
            assertThat(texts(view(r, r.p(0)).get("myBallot").get("menuIds"))).contains(donkatsu);
            // 새로 생긴 쪽은 카탈로그 메뉴라 분류 없이 카탈로그로 연결된다 (v1.1 카탈로그, CONTRACT §3.5)
            assertThat(jdbc.queryForList("SELECT origin FROM room_menu WHERE name_key IN ('돈가스', '치즈돈가스')", String.class))
                    .containsExactlyInAnyOrder("DEFAULT", "CATALOG");
            // 카탈로그에 없는 이름의 직접 추가는 분류가 필요 (마라샹궈는 v1.1 카탈로그에 들어가서 다른 이름으로 확인)
            ballot(r, r.p(1), "{\"menus\":[{\"customName\":\"우리집특제비빔국수\"}]}").andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error.fields.category").exists());
        }

        @Test
        void catalogSearchFindsAliasAndCatalog() throws Exception {
            Room r = started(2);
            JsonNode all = json(getAs(r.p(1), "/api/rooms/" + r.code() + "/catalog"));
            assertThat(all.get("items").size()).isEqualTo(20);
            JsonNode alias = json(getAs(r.p(1), "/api/rooms/" + r.code() + "/catalog?q=돈까스"));
            assertThat(alias.get("items").get(0).get("name").asText()).isEqualTo("돈가스");
            // 그리드 카드가 돈가스이면 방 메뉴로, 치즈돈가스이면 카탈로그 메뉴로 나온다
            boolean cardIsDonkatsu = false;
            for (JsonNode m : view(r, r.host()).get("menus")) cardIsDonkatsu |= m.get("name").asText().equals("돈가스");
            assertThat(alias.get("items").get(0).get("inRoom").asBoolean()).isEqualTo(cardIsDonkatsu);
            assertThat(alias.get("exactMatch").asBoolean()).isTrue();
            // 카탈로그에 없는 이름만 직접 추가 대상 (마라샹궈는 v1.1 카탈로그 메뉴라 exactMatch)
            assertThat(json(getAs(r.p(1), "/api/rooms/" + r.code() + "/catalog?q=우리집특제비빔국수")).get("exactMatch").asBoolean()).isFalse();
            assertThat(json(getAs(r.p(1), "/api/rooms/" + r.code() + "/catalog?q=마라샹궈")).get("exactMatch").asBoolean()).isTrue();
            // 영어 이름은 방 후보의 영문명으로 찾는다. 피자 계열은 고정이라 어떤 피자 카드든 방에 있다.
            JsonNode en = json(getAs(r.p(1), "/api/rooms/" + r.code() + "/catalog?q=pizza"));
            assertThat(en.get("items").get(0).get("nameEn").asText()).containsIgnoringCase("pizza");
            assertThat(en.get("items").get(0).get("inRoom").asBoolean()).isTrue();
        }

        @Test
        void thirtySixCandidatesFromTwelvePeople() throws Exception {
            Room r = started(12);
            for (int i = 0; i < 12; i++) {
                StringJoiner j = new StringJoiner(",", "{\"menus\":[", "]}");
                for (int k = 0; k < 3; k++) j.add("{\"customName\":\"특별메뉴" + i + "-" + k + "\",\"category\":\"OTHER\"}");
                ballot(r, r.p(i), j.toString()).andExpect(status().isCreated());
            }
            JsonNode v = view(r, r.host());
            assertThat(v.get("state").asText()).isEqualTo("VETO");
            assertThat(v.get("candidateIds").size()).isEqualTo(36);
        }

        @Test
        void emptySuggestionsCanRetryOrEnd() throws Exception {
            Room r = started(2);
            String first = phaseId(r);
            ballot(r, r.p(0), ids()).andExpect(status().isCreated());
            ballot(r, r.p(1), ids()).andExpect(status().isCreated())
                    .andExpect(jsonPath("$.state").value("NO_SUGGESTIONS"));

            post(r.p(1), "/api/rooms/" + r.code() + "/suggestion-retries", null).andExpect(status().isForbidden());
            post(r.host(), "/api/rooms/" + r.code() + "/suggestion-retries", null).andExpect(status().isOk())
                    .andExpect(jsonPath("$.state").value("SUGGEST"))
                    .andExpect(jsonPath("$.phase.attempt").value(2));
            // 지난 단계로 늦게 온 표는 거절, 이전 표는 보관
            post(r.p(0), "/api/rooms/" + r.code() + "/phases/" + first + "/ballots", ids())
                    .andExpect(status().isConflict()).andExpect(jsonPath("$.error.code").value("PHASE_CLOSED"));
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM ballot", Integer.class)).isEqualTo(2);

            ballot(r, r.p(0), ids()).andExpect(status().isCreated());
            ballot(r, r.p(1), ids()).andExpect(jsonPath("$.state").value("NO_SUGGESTIONS"));
            post(r.host(), "/api/rooms/" + r.code() + "/end", null).andExpect(status().isOk())
                    .andExpect(jsonPath("$.state").value("CLOSED"))
                    .andExpect(jsonPath("$.closeReason").value("NO_SUGGESTIONS"));
        }
    }

    // ------------------------------------------------------------ T06 2차 제외

    @Nested
    class T06_Veto {
        @Test
        void absoluteVetoExcludesAndTiedHighestGoToChoose() throws Exception {
            Room r = toVeto(3, "스테이크", "서브웨이", "김치찌개");
            String pizza = menuId(r, "스테이크"), chicken = menuId(r, "서브웨이"), ramen = menuId(r, "김치찌개");
            ballot(r, r.p(0), vetoes()).andExpect(status().isCreated()); // 뺄 메뉴 없음
            ballot(r, r.p(1), vetoes(ramen, "CANNOT_EAT")).andExpect(status().isCreated());
            // 마감 전에는 결과가 공개되지 않는다
            JsonNode before = json(getAs(r.p(2), "/api/rooms/" + r.code() + "/result"));
            assertThat(before.get("veto").isNull()).isTrue();

            ballot(r, r.p(2), vetoes()).andExpect(status().isCreated())
                    .andExpect(jsonPath("$.state").value("CHOOSE"));
            assertThat(texts(view(r, r.host()).get("candidateIds"))).containsExactly(pizza, chicken);

            JsonNode result = json(getAs(r.p(0), "/api/rooms/" + r.code() + "/result"));
            JsonNode excluded = result.get("veto").get("excluded").get(0);
            assertThat(excluded.get("name").asText()).isEqualTo("김치찌개");
            assertThat(excluded.get("reasons").get("CANNOT_EAT").get("count").asInt()).isEqualTo(1);
            assertThat(texts(excluded.get("reasons").get("CANNOT_EAT").get("nicknames"))).isEmpty();
            assertThat(texts(excluded.get("reasons").get("PREFERENCE").get("nicknames"))).isEmpty();
            // 외부인은 결과를 볼 수 없다
            getAs(new Browser(), "/api/rooms/" + r.code() + "/result").andExpect(status().isUnauthorized());
        }

        @Test
        void unlimitedVetoesButOneReasonEach() throws Exception {
            Room r = toVeto(3, "스테이크", "서브웨이");
            String pizza = menuId(r, "스테이크"), chicken = menuId(r, "서브웨이");
            ballot(r, r.p(0), vetoes(pizza, "PREFERENCE", pizza, "CANNOT_EAT")).andExpect(status().isBadRequest());
            ballot(r, r.p(0), vetoes(pizza, "ALLERGY")).andExpect(status().isBadRequest());
            ballot(r, r.p(0), vetoes(menuId(r, "마라탕"), "PREFERENCE")).andExpect(status().isBadRequest()); // 후보 아님
            ballot(r, r.p(0), vetoes(pizza, "PREFERENCE")).andExpect(status().isBadRequest());
            ballot(r, r.p(2), vetoes(pizza, "PREFERENCE", chicken, "CANNOT_EAT")).andExpect(status().isCreated());
        }

        /**
         * v1.1 정책 변경(명세 §9.4): 최초 실패 뒤 재추천 여부는 방장 단독 선택(/method)이 아니라
         * 참가자 전원이 60초 안에 투표한다. 그래서 방장 혼자 END를 보내던 기대값을 전원 END 투표로 바꿨다.
         */
        @Test
        void absoluteExclusionsOpenFailureAndAllowEnd() throws Exception {
            Room r = toVeto(2, "스테이크", "서브웨이");
            ballot(r, r.p(0), vetoes(menuId(r, "서브웨이"), "CANNOT_EAT")).andExpect(status().isCreated());
            ballot(r, r.p(1), vetoes(menuId(r, "스테이크"), "CANNOT_EAT"))
                    .andExpect(jsonPath("$.state").value("FAILED"))
                    .andExpect(jsonPath("$.phase.kind").value("RETRY"));
            post(r.host(), "/api/rooms/" + r.code() + "/method", "{\"method\":\"END\"}")
                    .andExpect(status().is4xxClientError());   // 방장 단독 결정 경로는 없다
            ballot(r, r.p(0), "{\"method\":\"RECOMMEND\"}").andExpect(status().isBadRequest());
            ballot(r, r.p(0), "{\"method\":\"END\"}").andExpect(status().isCreated());
            ballot(r, r.p(1), "{\"method\":\"END\"}")
                    .andExpect(jsonPath("$.state").value("CLOSED"))
                    .andExpect(jsonPath("$.closeReason").value("ALL_VETOED"))
                    .andExpect(jsonPath("$.decision").doesNotExist());
        }

        @Test
        void singleSurvivorIsDecided() throws Exception {
            Room r = toVeto(2, "스테이크", "서브웨이");
            ballot(r, r.p(0), vetoes()).andExpect(status().isCreated());
            ballot(r, r.p(1), vetoes(menuId(r, "스테이크"), "CANNOT_EAT"))
                    .andExpect(jsonPath("$.state").value("CLOSED"))
                    .andExpect(jsonPath("$.decision.name").value("서브웨이"))
                    .andExpect(jsonPath("$.decision.method").value("VETO_SINGLE"));
        }
    }

    @Test
    void zeroScoreIsValidAndRecommendationCanEndWithNoChoices() throws Exception {
        Room r = toVeto(2, "스테이크", "서브웨이");
        ballot(r, r.p(0), vetoes(menuId(r, "서브웨이"), "PREFERENCE")).andExpect(status().isCreated());
        ballot(r, r.p(1), vetoes(menuId(r, "스테이크"), "CANNOT_EAT"))
                .andExpect(jsonPath("$.state").value("CLOSED"))
                .andExpect(jsonPath("$.decision.name").value("서브웨이"));
        Room failed = toVeto(2, "스테이크", "서브웨이");
        ballot(failed, failed.p(0), vetoes(menuId(failed, "서브웨이"), "CANNOT_EAT"));
        ballot(failed, failed.p(1), vetoes(menuId(failed, "스테이크"), "CANNOT_EAT"))
                .andExpect(jsonPath("$.state").value("FAILED"));
        // 재추천 여부는 전원 투표 (명세 §9.4)
        ballot(failed, failed.p(0), "{\"method\":\"RETRY\"}").andExpect(status().isCreated());
        ballot(failed, failed.p(1), "{\"method\":\"RETRY\"}").andExpect(jsonPath("$.state").value("REASONS"));
        ballot(failed, failed.p(0), "{}").andExpect(status().isCreated());
        ballot(failed, failed.p(1), "{}").andExpect(jsonPath("$.state").value("RECOMMEND"));
        ballot(failed, failed.p(0), "{\"recommendationIds\":[]}");
        ballot(failed, failed.p(1), "{\"recommendationIds\":[]}")
                .andExpect(jsonPath("$.closeReason").value("RECOMMENDATION_FAILED"));
    }

    // ------------------------------------------------------------ T07 동시성·조기 마감

    @Nested
    class T07_Concurrency {
        @Test
        void simultaneousLastBallotsTransitionOnce() throws Exception {
            for (int round = 0; round < 3; round++) {
                cleanDatabase();
                Room r = started(3);
                String phase = phaseId(r);
                String pizza = menuId(r, "스테이크");
                ballot(r, r.p(0), ids(pizza)).andExpect(status().isCreated());
                Long[] guestIds = {
                        jdbc.queryForObject("SELECT guest_id FROM participant WHERE nickname='친구1'", Long.class),
                        jdbc.queryForObject("SELECT guest_id FROM participant WHERE nickname='친구2'", Long.class)};

                ExecutorService pool = Executors.newFixedThreadPool(2);
                CountDownLatch go = new CountDownLatch(1);
                List<Future<?>> fs = new ArrayList<>();
                for (Long g : guestIds) {
                    fs.add(pool.submit(() -> {
                        go.await();
                        voting.submit(Actor.guest(g), r.code(), phase,
                                new BallotInput(List.of(new BallotInput.MenuChoice(pizza, null, null)), null, null));
                        return null;
                    }));
                }
                go.countDown();
                for (Future<?> f : fs) f.get(10, TimeUnit.SECONDS);
                pool.shutdown();

                assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM ballot", Integer.class)).isEqualTo(3);
                assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM room_phase WHERE kind='VETO'", Integer.class)).isEqualTo(1);
                assertThat(view(r, r.host()).get("state").asText()).isEqualTo("VETO");
            }
        }

        @Test
        void earlyCloseRules() throws Exception {
            Room r = started(3);
            String closeUrl = "/api/rooms/" + r.code() + "/phases/" + phaseId(r) + "/close";
            post(r.host(), closeUrl, "{\"confirm\":true}").andExpect(status().isConflict())
                    .andExpect(jsonPath("$.error.code").value("NO_BALLOTS"));
            ballot(r, r.p(1), ids(menuId(r, "스테이크"))).andExpect(status().isCreated());
            post(r.p(1), closeUrl, "{\"confirm\":true}").andExpect(status().isForbidden());
            post(r.host(), closeUrl, "{\"confirm\":false}").andExpect(status().isBadRequest());
            post(r.host(), closeUrl, "{\"confirm\":true}").andExpect(status().isOk())
                    .andExpect(jsonPath("$.state").value("VETO"));
            // 1차 미제출자도 2차에 참여할 수 있다
            ballot(r, r.p(2), vetoes()).andExpect(status().isCreated());
            // 이미 마감한 단계를 다시 마감하면 거절
            post(r.host(), closeUrl, "{\"confirm\":true}").andExpect(status().isConflict());
        }

        @Test
        void simultaneousCloseAndLastBallot() throws Exception {
            Room r = started(2);
            String phase = phaseId(r);
            String pizza = menuId(r, "스테이크");
            ballot(r, r.p(0), ids(pizza)).andExpect(status().isCreated());
            Long hostGuest = jdbc.queryForObject("SELECT guest_id FROM participant WHERE nickname='방장'", Long.class);
            Long friendGuest = jdbc.queryForObject("SELECT guest_id FROM participant WHERE nickname='친구1'", Long.class);

            ExecutorService pool = Executors.newFixedThreadPool(2);
            CountDownLatch go = new CountDownLatch(1);
            Future<?> a = pool.submit(() -> { go.await(); try { voting.closeEarly(Actor.guest(hostGuest), r.code(), phase, true); } catch (RuntimeException ignored) {} return null; });
            Future<?> b = pool.submit(() -> { go.await(); try { voting.submit(Actor.guest(friendGuest), r.code(), phase,
                    new BallotInput(List.of(), null, null)); } catch (RuntimeException ignored) {} return null; });
            go.countDown();
            a.get(10, TimeUnit.SECONDS);
            b.get(10, TimeUnit.SECONDS);
            pool.shutdown();
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM room_phase WHERE kind='VETO'", Integer.class)).isEqualTo(1);
        }
    }

    // ------------------------------------------------------------ 3차 다수결

    @Nested
    class Majority {
        private Room toChoose() throws Exception {
            Room r = toVeto(3, "스테이크", "서브웨이", "김치찌개");
            for (int i = 0; i < 3; i++) ballot(r, r.p(i), vetoes()).andExpect(status().isCreated());
            assertThat(view(r, r.host()).get("state").asText()).isEqualTo("CHOOSE");
            return r;
        }

        private void method(Room r, int person, String method) throws Exception {
            ballot(r, r.p(person), "{\"method\":\"" + method + "\"}").andExpect(status().is2xxSuccessful());
        }

        /**
         * v1.1 정책 변경(명세 §9.3): 공동 최고 계열이면 방장 단독 선택이 아니라 참가자 전원이
         * 다시 투표하기 / 랜덤 / 이대로 마치기 중 하나를 고른다. 방장 단독 /method 경로는 최초 실패에서도 없어졌다(§9.4).
         */
        @Test
        void everyoneVotesMethodAndRevoteOpensTimedRunoff() throws Exception {
            Room r = toChoose();
            post(r.host(), "/api/rooms/" + r.code() + "/method", "{\"method\":\"END\"}").andExpect(status().is4xxClientError());
            JsonNode v = view(r, r.p(1));
            assertThat(v.get("phase").get("kind").asText()).isEqualTo("METHOD");
            assertThat(v.get("tiedFamilies").size()).isEqualTo(3);
            assertThat(Instant.parse(v.get("phaseDueAt").asText())).isEqualTo(clock.instant().plusSeconds(60));
            ballot(r, r.p(1), "{\"method\":\"GAME\"}").andExpect(status().isBadRequest());
            // 1:1:1 동률 → 다시 투표 > 랜덤 > 종료
            method(r, 0, "END");
            method(r, 1, "RANDOM");
            method(r, 2, "REVOTE");
            v = view(r, r.host());
            assertThat(v.get("state").asText()).isEqualTo("MAJORITY");
            assertThat(v.get("myBallot").isNull()).isTrue();
            assertThat(Instant.parse(v.get("phaseDueAt").asText())).isEqualTo(clock.instant().plusSeconds(60));

            String pizza = menuId(r, "스테이크"), chicken = menuId(r, "서브웨이");
            ballot(r, r.p(0), "{\"menuId\":\"" + pizza + "\"}").andExpect(status().isCreated());
            // 마감 전에는 득표 대신 진행 상태만
            assertThat(json(getAs(r.p(0), "/api/rooms/" + r.code() + "/result")).get("majority").isNull()).isTrue();
            ballot(r, r.p(1), "{\"menuId\":\"" + pizza + "\"}").andExpect(status().isCreated());
            ballot(r, r.p(2), "{\"menuId\":\"" + chicken + "\"}")
                    .andExpect(jsonPath("$.state").value("CLOSED"))
                    .andExpect(jsonPath("$.decision.name").value("스테이크"))
                    .andExpect(jsonPath("$.decision.method").value("MAJORITY"));
        }

        @Test
        void runoffReTieSpinsUniformRouletteOnceAmongReTied() throws Exception {
            Room r = toChoose();
            for (int i = 0; i < 3; i++) method(r, i, "REVOTE");
            String pizza = menuId(r, "스테이크"), chicken = menuId(r, "서브웨이"), ramen = menuId(r, "김치찌개");
            ballot(r, r.p(0), "{\"menuId\":\"" + pizza + "\"}");
            ballot(r, r.p(1), "{\"menuId\":\"" + chicken + "\"}");
            post(r.host(), "/api/rooms/" + r.code() + "/phases/" + phaseId(r) + "/close", "{\"confirm\":true}")
                    .andExpect(jsonPath("$.state").value("GAME_REVEAL"));
            JsonNode v = view(r, r.host());
            assertThat(texts(v.get("candidateIds"))).containsExactlyInAnyOrder(pizza, chicken).doesNotContain(ramen);
            String winner = v.get("game").get("reveal").get("winnerId").asText();
            assertThat(view(r, r.p(1)).get("game").get("reveal").get("winnerId").asText()).isEqualTo(winner); // 다시 뽑지 않음
            clock.advance(Duration.ofSeconds(5));
            getAs(r.host(), "/api/rooms/" + r.code())
                    .andExpect(jsonPath("$.state").value("CLOSED"))
                    .andExpect(jsonPath("$.decision.menuId").value(winner))
                    .andExpect(jsonPath("$.decision.method").value("RUNOFF_RANDOM"));
        }

        @Test
        void randomMethodUsesAllTiedFamiliesEqually() throws Exception {
            Room r = toChoose();
            method(r, 0, "RANDOM");
            method(r, 1, "RANDOM");
            method(r, 2, "END");
            JsonNode v = view(r, r.host());
            assertThat(v.get("state").asText()).isEqualTo("GAME_REVEAL");
            assertThat(v.get("candidateIds").size()).isEqualTo(3);
            for (JsonNode slice : v.get("game").get("reveal").get("wheel")) assertThat(slice.get("weight").asInt()).isEqualTo(1);
            clock.advance(Duration.ofSeconds(5));
            getAs(r.host(), "/api/rooms/" + r.code()).andExpect(jsonPath("$.decision.method").value("TIE_RANDOM"));
        }

        @Test
        void noMethodVotesWithin60sEndsAsTie() throws Exception {
            Room r = toChoose();
            clock.advance(Duration.ofSeconds(59)); // UI-22: 동점 재투표 60초
            assertThat(view(r, r.host()).get("state").asText()).isEqualTo("CHOOSE");
            clock.advance(Duration.ofSeconds(1));
            getAs(r.host(), "/api/rooms/" + r.code())
                    .andExpect(jsonPath("$.state").value("CLOSED"))
                    .andExpect(jsonPath("$.closeReason").value("TIE_ENDED"))
                    .andExpect(jsonPath("$.decision").doesNotExist())
                    .andExpect(jsonPath("$.tiedFamilies.length()").value(3)); // 공동 후보는 남는다
        }

        @Test
        void runoffWithoutVotesEndsWithOriginalTie() throws Exception {
            Room r = toChoose();
            method(r, 0, "REVOTE");
            post(r.host(), "/api/rooms/" + r.code() + "/phases/" + phaseId(r) + "/close", "{\"confirm\":true}")
                    .andExpect(jsonPath("$.state").value("MAJORITY"));
            clock.advance(Duration.ofSeconds(59)); // 결선 기한 60초 (UI-22): 직전까지는 그대로
            getAs(r.host(), "/api/rooms/" + r.code()).andExpect(jsonPath("$.state").value("MAJORITY"));
            clock.advance(Duration.ofSeconds(1));
            getAs(r.host(), "/api/rooms/" + r.code())
                    .andExpect(jsonPath("$.state").value("CLOSED"))
                    .andExpect(jsonPath("$.closeReason").value("TIE_ENDED"))
                    .andExpect(jsonPath("$.tiedFamilies.length()").value(3));
        }

        @Test
        void endNeedsMostValidVotes() throws Exception {
            Room r = toChoose();
            method(r, 0, "END");
            method(r, 1, "END");
            method(r, 2, "RANDOM");
            getAs(r.host(), "/api/rooms/" + r.code())
                    .andExpect(jsonPath("$.state").value("CLOSED"))
                    .andExpect(jsonPath("$.closeReason").value("TIE_ENDED"));
        }
    }

    // ------------------------------------------------------------ T09 24시간 유휴 종료

    @Nested
    class T09_Idle {
        @Test
        void idleRoomClosesButKeepsFinishedResults() throws Exception {
            Room r = toVeto(2, "스테이크", "서브웨이");
            clock.advance(Duration.ofHours(23));
            // 폴링·heartbeat는 활동이 아니다
            getAs(r.host(), "/api/rooms/" + r.code());
            post(r.host(), "/api/rooms/" + r.code() + "/heartbeat", null);
            clock.advance(Duration.ofHours(1).plusSeconds(1));
            getAs(r.host(), "/api/rooms/" + r.code())
                    .andExpect(jsonPath("$.state").value("CLOSED"))
                    .andExpect(jsonPath("$.closeReason").value("IDLE_TIMEOUT"));
            JsonNode result = json(getAs(r.host(), "/api/rooms/" + r.code() + "/result"));
            assertThat(result.get("suggest").get("candidates").size()).isEqualTo(2); // 1차 결과 유지
            assertThat(result.get("veto").isNull()).isTrue();
        }

        @Test
        void progressActionExtends() throws Exception {
            Room r = started(2);
            clock.advance(Duration.ofHours(23));
            ballot(r, r.p(0), ids(menuId(r, "스테이크"))).andExpect(status().isCreated());
            clock.advance(Duration.ofHours(2));
            assertThat(view(r, r.host()).get("state").asText()).isEqualTo("SUGGEST");
        }

        @Test
        void lateWriteFailsButExpiryCommits() throws Exception {
            Room r = started(2);
            String phase = phaseId(r);
            clock.advance(Duration.ofHours(25));
            post(r.p(0), "/api/rooms/" + r.code() + "/phases/" + phase + "/ballots", ids())
                    .andExpect(status().isConflict());
            assertThat(jdbc.queryForObject("SELECT close_reason FROM battle_room", String.class)).isEqualTo("IDLE_TIMEOUT");
        }
    }
}
