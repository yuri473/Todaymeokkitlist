package com.todaymeokkit.csv;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.todaymeokkit.support.MySqlIntegrationTest;
import com.todaymeokkit.support.RequiresMySql;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

/** 인수 테스트 T14 (명세 §9, §11): CSV 업로드·다운로드. */
@RequiresMySql
class CsvFlowTest extends MySqlIntegrationTest {

    private ResultActions upload(Browser b, String code, String filename, String contentType, byte[] bytes) throws Exception {
        MockMultipartHttpServletRequestBuilder req = MockMvcRequestBuilders.multipart("/api/rooms/" + code + "/menu-imports");
        req.file(new MockMultipartFile("file", filename, contentType, bytes)).with(csrf());
        if (b.guest != null) req.cookie(b.cookies());
        return mvc.perform(req);
    }

    private ResultActions upload(Browser b, String code, String csv) throws Exception {
        return upload(b, code, "menus.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8));
    }

    private int menuCount(Browser b, String code) throws Exception {
        return json(getAs(b, "/api/rooms/" + code)).get("menus").size();
    }

    private static byte[] bom(String s) {
        byte[] body = s.getBytes(StandardCharsets.UTF_8);
        byte[] out = new byte[body.length + 3];
        out[0] = (byte) 0xEF; out[1] = (byte) 0xBB; out[2] = (byte) 0xBF;
        System.arraycopy(body, 0, out, 3, body.length);
        return out;
    }

    @Nested
    class Upload {
        @Test
        void utf8WithBomAndQuotedFieldsIsAdded() throws Exception {
            Browser host = new Browser();
            String code = createRoom(host, "민지");
            int base = menuCount(host, code);
            String csv = "name,category\r\n우리동네마라샹궈,CHINESE\r\n\"감자탕, 뼈해장국\",KOREAN\r\n\"\"\"특\"\" 냉면\",KOREAN\r\n\r\n";
            upload(host, code, "menus.csv", "application/vnd.ms-excel", bom(csv)) // 윈도우 MIME도 허용
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.added.length()").value(3))
                    .andExpect(jsonPath("$.added[1].name").value("감자탕, 뼈해장국"))
                    .andExpect(jsonPath("$.added[2].name").value("\"특\" 냉면"))
                    .andExpect(jsonPath("$.csvTotal").value(3));
            JsonNode menus = json(getAs(host, "/api/rooms/" + code)).get("menus");
            assertThat(menus.size()).isEqualTo(base + 3);
            assertThat(menus.get(base).get("origin").asText()).isEqualTo("CSV"); // 기본 그리드 뒤에 붙는다
        }

        @Test
        void anyErrorRollsBackWithRowNumbers() throws Exception {
            Browser host = new Browser();
            String code = createRoom(host, "민지");
            int base = menuCount(host, code);
            // 그리드 밖 이름(우리동네마라샹궈)과, 매 방 고정 계열 카드인 서브웨이의 별칭(써브웨이)
            String csv = "name,category\n우리동네마라샹궈,CHINESE\n써브웨이,OTHER\n쌀국수,VIETNAMESE\n우리동네마라샹궈,CHINESE\n,KOREAN\n";
            MvcResult r = upload(host, code, csv).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error.code").value("CSV_INVALID")).andReturn();
            List<Integer> rows = new ArrayList<>();
            json(r).get("error").get("rows").forEach(x -> rows.add(x.get("row").asInt()));
            // 3행 써브웨이(=서브웨이, 별칭으로 기존 후보와 중복), 4행 분류 오류, 5행 파일 안 중복, 6행 빈 이름
            assertThat(rows).containsExactly(3, 4, 5, 6);
            assertThat(menuCount(host, code)).isEqualTo(base); // 한 줄도 반영 안 됨
        }

        @Test
        void headerEncodingAndSyntaxErrors() throws Exception {
            Browser host = new Browser();
            String code = createRoom(host, "민지");
            upload(host, code, "menu,type\n피자2,WESTERN\n").andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error.rows[0].row").value(1));
            byte[] eucKr = "name,category\n김치볶음밥,KOREAN\n".getBytes(java.nio.charset.Charset.forName("EUC-KR"));
            upload(host, code, "m.csv", "text/csv", eucKr).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error.rows[0].row").value(2))
                    .andExpect(jsonPath("$.error.rows[0].message").value(org.hamcrest.Matchers.containsString("UTF-8")));
            upload(host, code, "name,category\n\"닫히지 않음,KOREAN\n").andExpect(status().isBadRequest());
            upload(host, code, "name,category\n피자빵,WESTERN,extra\n").andExpect(status().isBadRequest());
        }

        @Test
        void sizeTypeAndCumulativeLimits() throws Exception {
            Browser host = new Browser();
            String code = createRoom(host, "민지");
            int base = menuCount(host, code);
            byte[] big = ("name,category\n" + "x".repeat(70_000)).getBytes(StandardCharsets.UTF_8);
            upload(host, code, "big.csv", "text/csv", big).andExpect(status().isPayloadTooLarge());
            upload(host, code, "menus.xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                    "x".getBytes()).andExpect(status().isUnsupportedMediaType());

            StringBuilder thirty = new StringBuilder("name,category\n");
            for (int i = 1; i <= 30; i++) thirty.append("특별메뉴").append(i).append(",OTHER\n");
            upload(host, code, thirty.toString()).andExpect(status().isCreated());
            StringBuilder seven = new StringBuilder("name,category\n");
            for (int i = 31; i <= 37; i++) seven.append("특별메뉴").append(i).append(",OTHER\n");
            upload(host, code, seven.toString()).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error.code").value("CSV_LIMIT"));
            assertThat(menuCount(host, code)).isEqualTo(base + 30);
        }

        @Test
        void hostLobbyOnlyAndDelete() throws Exception {
            Browser host = new Browser(), friend = new Browser();
            String code = createRoom(host, "민지");
            join(friend, code, "준호");
            int base = menuCount(host, code);
            upload(friend, code, "name,category\n우리동네마라샹궈,CHINESE\n").andExpect(status().isForbidden());
            String id = json(upload(host, code, "name,category\n우리동네마라샹궈,CHINESE\n")).get("added").get(0).get("id").asText();

            String defaultId = json(getAs(host, "/api/rooms/" + code)).get("menus").get(0).get("id").asText();
            mvc.perform(MockMvcRequestBuilders.delete("/api/rooms/" + code + "/menus/" + defaultId).with(csrf()).cookie(host.cookies()))
                    .andExpect(status().isBadRequest()); // 대표 메뉴는 못 지움
            mvc.perform(MockMvcRequestBuilders.delete("/api/rooms/" + code + "/menus/" + id).with(csrf()).cookie(friend.cookies()))
                    .andExpect(status().isForbidden());
            mvc.perform(MockMvcRequestBuilders.delete("/api/rooms/" + code + "/menus/" + id).with(csrf()).cookie(host.cookies()))
                    .andExpect(status().isNoContent());
            assertThat(menuCount(host, code)).isEqualTo(base);

            post(host, "/api/rooms/" + code + "/start", "{}").andExpect(status().isOk());
            upload(host, code, "name,category\n우리동네마라샹궈,CHINESE\n").andExpect(status().isConflict());
        }
    }

    @Nested
    class Download {
        /** 3명, CSV 메뉴 "=SUM(A1)" 포함. 1차에 스테이크·서브웨이·=SUM, 2차에 서브웨이 PREFERENCE, 스테이크 CANNOT_EAT 1명씩 */
        private String closedRoom(Browser host, Browser a, Browser b) throws Exception {
            String code = createRoom(host, "민지");
            join(a, code, "준호");
            join(b, code, "수아");
            upload(host, code, "name,category\n=SUM(A1),OTHER\n").andExpect(status().isCreated());
            post(host, "/api/rooms/" + code + "/start", "{}");
            JsonNode v = json(getAs(host, "/api/rooms/" + code));
            String pizza = null, chicken = null, formula = null;
            for (JsonNode m : v.get("menus")) {
                switch (m.get("name").asText()) {
                    case "스테이크" -> pizza = m.get("id").asText();
                    case "서브웨이" -> chicken = m.get("id").asText();
                    case "=SUM(A1)" -> formula = m.get("id").asText();
                    default -> { }
                }
            }
            String phase = v.get("phaseId").asText();
            post(host, "/api/rooms/" + code + "/phases/" + phase + "/ballots",
                    "{\"menus\":[{\"menuId\":\"" + pizza + "\"},{\"menuId\":\"" + chicken + "\"},{\"menuId\":\"" + formula + "\"}]}");
            post(a, "/api/rooms/" + code + "/phases/" + phase + "/ballots", "{\"menus\":[]}");
            post(b, "/api/rooms/" + code + "/phases/" + phase + "/ballots", "{\"menus\":[]}");
            phase = json(getAs(host, "/api/rooms/" + code)).get("phaseId").asText();
            post(host, "/api/rooms/" + code + "/phases/" + phase + "/ballots", "{\"vetoes\":[]}");
            post(a, "/api/rooms/" + code + "/phases/" + phase + "/ballots",
                    "{\"vetoes\":[{\"menuId\":\"" + pizza + "\",\"reason\":\"CANNOT_EAT\"}]}");
            post(b, "/api/rooms/" + code + "/phases/" + phase + "/ballots",
                    "{\"vetoes\":[{\"menuId\":\"" + chicken + "\",\"reason\":\"PREFERENCE\"}]}");
            return code; // 생존 1개(=SUM) → 자동 확정
        }

        @Test
        void resultCsvFormatAndSafety() throws Exception {
            Browser host = new Browser(), a = new Browser(), b = new Browser();
            String code = closedRoom(host, a, b);
            MvcResult r = getAs(host, "/api/rooms/" + code + "/result.csv")
                    .andExpect(status().isOk())
                    .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.startsWith("attachment")))
                    .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("no-store")))
                    .andExpect(content().contentTypeCompatibleWith("text/csv"))
                    .andReturn();
            byte[] bytes = r.getResponse().getContentAsByteArray();
            assertThat(bytes[0] & 0xFF).isEqualTo(0xEF); // UTF-8 BOM
            String text = new String(bytes, StandardCharsets.UTF_8).substring(1);
            assertThat(text).isEqualTo("menu_name,survives,preference_veto_count,cannot_eat_count,final_choice\r\n"
                    + "스테이크,false,0,1,false\r\n"
                    + "서브웨이,true,1,0,false\r\n" // v1.1 §9.2: 제안 1 − 불호 1 = 0점은 탈락이 아닌 유효 후보
                    + "'=SUM(A1),true,0,0,true\r\n");
            assertThat(text).doesNotContain("민지").doesNotContain("준호").doesNotContain("수아"); // 닉네임 없음
        }

        @Test
        void hostOnlyAndHeaderOnlyBeforeVeto() throws Exception {
            Browser host = new Browser(), friend = new Browser();
            String code = createRoom(host, "민지");
            join(friend, code, "준호");
            getAs(friend, "/api/rooms/" + code + "/result.csv").andExpect(status().isForbidden());
            getAs(new Browser(), "/api/rooms/" + code + "/result.csv").andExpect(status().isUnauthorized());
            String text = getAs(host, "/api/rooms/" + code + "/result.csv").andReturn().getResponse()
                    .getContentAsString(StandardCharsets.UTF_8);
            assertThat(text).isEqualTo("﻿menu_name,survives,preference_veto_count,cannot_eat_count,final_choice\r\n");
        }

        @Test
        void csvMenuReachesVetoOnlyWhenSuggested() throws Exception {
            Browser host = new Browser(), friend = new Browser();
            String code = createRoom(host, "민지");
            join(friend, code, "준호");
            String csvId = json(upload(host, code, "name,category\n우리동네마라샹궈,CHINESE\n")).get("added").get(0).get("id").asText();
            post(host, "/api/rooms/" + code + "/start", "{}");
            String phase = json(getAs(host, "/api/rooms/" + code)).get("phaseId").asText();
            post(host, "/api/rooms/" + code + "/phases/" + phase + "/ballots", "{\"menus\":[{\"menuId\":\"" + csvId + "\"}]}");
            post(friend, "/api/rooms/" + code + "/phases/" + phase + "/ballots", "{\"menus\":[]}");
            JsonNode veto = json(getAs(host, "/api/rooms/" + code));
            assertThat(veto.get("candidateIds").toString()).isEqualTo("[\"" + csvId + "\"]");
        }
    }
}
