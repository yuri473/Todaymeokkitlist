package com.todaymeokkit.service;

import static org.junit.jupiter.api.Assertions.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.todaymeokkit.catalog.CatalogSnapshot;
import com.todaymeokkit.catalog.TsvCatalogReader;
import java.io.InputStream;
import java.util.*;
import java.util.stream.Stream;
import java.util.zip.GZIPInputStream;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

/**
 * Java 이식이 참조 구현(reference/integration_lab_v0.5/recommend.py)과 같은 결과를 내는지 확인한다.
 * golden.json.gz는 시나리오 입력 53개 × 설정 3개(basic, all, hybrid_seeded=승인 설정)의 참조 출력이다.
 * 다시 만들 때: python3 -I reference/tools/export_recommend_golden.py
 * 카드·그룹·문구뿐 아니라 메뉴 223개 전부의 점수와 제외 사유까지 비교한다.
 */
class RecommenderGoldenTest {

    static final CatalogSnapshot SNAPSHOT = TsvCatalogReader.fromClasspath("catalog");
    static final Recommender LAB = new Recommender(SNAPSHOT, true);
    static final ObjectMapper JSON = new ObjectMapper();

    static JsonNode golden() throws Exception {
        try (InputStream in = new GZIPInputStream(RecommenderGoldenTest.class.getResourceAsStream("/recommend/golden.json.gz"))) {
            return JSON.readTree(in);
        }
    }

    static List<String> strings(JsonNode node) {
        List<String> out = new ArrayList<>();
        if (node != null) node.forEach(n -> out.add(n.asText()));
        return out;
    }

    static Map<String, List<String>> lists(JsonNode node) {
        Map<String, List<String>> out = new LinkedHashMap<>();
        if (node != null) node.fields().forEachRemaining(e -> out.put(e.getKey(), strings(e.getValue())));
        return out;
    }

    static List<Recommender.Person> people(JsonNode array) {
        List<Recommender.Person> out = new ArrayList<>();
        for (JsonNode p : array) {
            out.add(new Recommender.Person(p.get("id").asText(), strings(p.get("proposals")), strings(p.get("dislikes")),
                    strings(p.get("vetoes")), lists(p.get("answers")), lists(p.get("strict_answers")),
                    lists(p.get("independent_answers")), !p.has("opinion_submitted") || p.get("opinion_submitted").asBoolean()));
        }
        return out;
    }

    static Recommender.Config config(String label, String caseName) {
        return switch (label) {
            case "basic" -> Recommender.Config.basic();
            case "all" -> Recommender.Config.basic().withSearchOnly(true);
            case "hybrid_seeded" -> Recommender.Config.approved(caseName);
            default -> throw new IllegalArgumentException(label);
        };
    }

    /** Java 결과를 참조 출력(compact)과 같은 모양의 JSON으로 바꾼다. */
    static JsonNode actual(Recommender.Result r) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("status", r.status());
        out.put("original", r.original());
        out.put("eligible_count", r.eligibleCount());
        List<Object> groups = new ArrayList<>();
        for (Recommender.Group g : r.groups()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("kind", g.kind());
            m.put("tag", g.tag());
            m.put("people", g.people());
            m.put("priority", g.priority());
            m.put("title", g.title());
            m.put("explanation", g.explanation());
            List<Object> menus = new ArrayList<>();
            for (Recommender.Card c : g.menus()) {
                Map<String, Object> x = new LinkedHashMap<>();
                x.put("menu_key", c.menuKey());
                x.put("name", c.name());
                x.put("score", c.score());
                x.put("strong_people", c.strongPeople());
                x.put("unknown_people", c.unknownPeople());
                x.put("positive_people", c.positivePeople());
                x.put("family_exception", c.familyException());
                x.put("unconfirmed_strong_tags", c.unconfirmedStrongTags());
                x.put("requires_confirmation", c.requiresConfirmation());
                x.put("confirmation_label", c.confirmationLabel());
                menus.add(x);
            }
            m.put("menus", menus);
            groups.add(m);
        }
        out.put("groups", groups);
        out.put("unselected_reasons", r.unselectedReasons().stream()
                .map(x -> Map.of("kind", x.kind(), "tag", x.tag(), "reason", x.reason())).toList());
        out.put("unconfirmed_strong_tags", r.unconfirmedStrongTags());
        out.put("notice", r.notice());
        Map<String, Object> audit = new LinkedHashMap<>();
        r.candidateAudit().forEach((k, a) -> audit.put(k, List.of(a.score(), a.strongPeople(), a.unknownPeople(),
                a.positivePeople(), a.familyException(), a.excluded())));
        out.put("audit", audit);
        return JSON.valueToTree(out);
    }

    @TestFactory
    Stream<DynamicTest> matchesReferenceOutput() throws Exception {
        JsonNode root = golden();
        List<DynamicTest> tests = new ArrayList<>();
        for (JsonNode c : root.get("cases")) {
            String name = c.get("name").asText();
            List<Recommender.Person> people = people(c.get("people"));
            c.get("runs").fields().forEachRemaining(run -> tests.add(DynamicTest.dynamicTest(name + " / " + run.getKey(), () -> {
                Recommender.Result result = LAB.recommend(people, config(run.getKey(), name));
                JsonNode expected = run.getValue();
                JsonNode got = actual(result);
                expected.fieldNames().forEachRemaining(field ->
                        assertEquals(expected.get(field), got.get(field), name + " / " + run.getKey() + " / " + field));
                // 입력 순서를 뒤집어도 그룹이 같아야 한다 (참조 run_integration의 역순 검사)
                List<Recommender.Person> reversed = new ArrayList<>(people);
                Collections.reverse(reversed);
                assertEquals(result.groups(), LAB.recommend(reversed, config(run.getKey(), name)).groups());
            })));
        }
        assertEquals(53 * 3, tests.size());
        return tests.stream();
    }

    // ---------------------------------------------------------------- run_integration.py의 표적 검사

    static List<Recommender.Person> caseInput(String name) throws Exception {
        for (JsonNode c : golden().get("cases")) if (c.get("name").asText().equals(name)) return people(c.get("people"));
        throw new IllegalArgumentException(name);
    }

    static String key(String nameKo) {
        return SNAPSHOT.menus().stream().filter(m -> m.nameKo().equals(nameKo)).findFirst().orElseThrow().catalogKey();
    }

    @Test
    void familyExceptionNeedsEveryReasonResolved() throws Exception {
        Recommender.Config exception = new Recommender.Config(2, 3, 6, 1, 2, true, true, true, true, false, true, "");
        assertTrue(LAB.recommend(caseInput("fry_family_exception"), exception).candidateAudit().get(key("오븐구이치킨")).excluded().isEmpty());
        assertFalse(LAB.recommend(caseInput("family_recent_blocks_exception"), exception).candidateAudit().get(key("오븐구이치킨")).excluded().isEmpty());
        assertTrue(LAB.recommend(caseInput("cheese_family_exception"), exception).candidateAudit().get(key("돈가스")).excluded().isEmpty());
    }

    @Test
    void spicyOperationalListIsElevenMenus() {
        assertEquals(11, SNAPSHOT.menus().stream().filter(m -> LAB.present(m.catalogKey(), "spicy")).count());
    }

    @Test
    void forgedInputIsRejected() throws Exception {
        List<Recommender.Person> light = caseInput("light_desire");
        Recommender.Person b = light.get(1);
        Recommender.Person forged = new Recommender.Person(b.id(), b.proposals(), b.dislikes(), b.vetoes(), b.answers(),
                Map.of(key("삼겹살"), List.of("hearty_negative")), b.independentAnswers(), true);
        assertThrows(IllegalArgumentException.class, () -> LAB.recommend(List.of(light.get(0), forged), Recommender.Config.basic()));

        List<Recommender.Person> allergy = caseInput("allergy_independent");
        Recommender.Person a = allergy.get(0);   // 제안자는 독립 체크를 할 수 없다
        Recommender.Person forgedA = new Recommender.Person(a.id(), a.proposals(), a.dislikes(), a.vetoes(), a.answers(),
                a.strictAnswers(), Map.of(key("깐쇼새우"), List.of("crustacean_allergy")), true);
        assertThrows(IllegalArgumentException.class, () -> LAB.recommend(List.of(forgedA, allergy.get(1)), Recommender.Config.basic()));

        List<Recommender.Person> hotpot = caseInput("spicy_hotpot_unchecked");
        Recommender.Person h = hotpot.get(1);    // 추가 체크가 없는 이유를 강한 조건으로 위조
        Recommender.Person forgedH = new Recommender.Person(h.id(), h.proposals(), h.dislikes(), h.vetoes(), h.answers(),
                Map.of(key("훠궈"), List.of("recent_negative")), h.independentAnswers(), true);
        assertThrows(IllegalArgumentException.class, () -> LAB.recommend(List.of(hotpot.get(0), forgedH), Recommender.Config.basic()));
    }

    @Test
    void unverifiedIndependentOptionIsNotOfferedInService() throws Exception {
        Recommender service = new Recommender(SNAPSHOT, false);
        assertTrue(service.independentOptions(key("깐쇼새우")).isEmpty());
        assertThrows(IllegalArgumentException.class,
                () -> service.recommend(caseInput("allergy_independent"), Recommender.Config.approved("room-1")));
    }

    @Test
    void approvedConfigNeedsStableKey() {
        assertThrows(IllegalArgumentException.class, () -> Recommender.Config.approved(" "));
    }
}
