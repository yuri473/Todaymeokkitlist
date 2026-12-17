package com.todaymeokkit.duel;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.todaymeokkit.duel.DuelRules.Entry;
import com.todaymeokkit.duel.DuelRules.Outcome;
import com.todaymeokkit.duel.DuelRules.Params;
import com.todaymeokkit.duel.DuelRules.Tap;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalLong;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

/** 채점·판정 규칙. 공통 사례(duel-cases.json)는 화면용 duel-core.js도 같은 결과를 내야 한다. */
class DuelRulesTest {
    private static final Path CASES = Path.of("src/test/resources/duel/duel-cases.json");

    private JsonNode cases() throws Exception {
        try (InputStream in = Files.newInputStream(CASES)) {
            return new ObjectMapper().readTree(in);
        }
    }

    @Test
    void sharedScoringCases() throws Exception {
        for (JsonNode c : cases().get("score")) {
            List<Tap> taps = new ArrayList<>();
            c.get("taps").forEach(t -> taps.add(new Tap(t.get(0).asDouble(), t.get(1).asInt())));
            DuelGame game = DuelGame.valueOf(c.get("game").asText());
            OptionalLong got = DuelRules.score(game, new Params(c.path("signalMs").asInt(0), List.of()), taps);
            JsonNode expected = c.get("expected");
            if (expected.isNull()) {
                assertThat(got).as(c.get("name").asText()).isEmpty();
            } else {
                assertThat(got).as(c.get("name").asText()).hasValue(expected.asLong());
            }
        }
    }

    /** 같은 사례를 Node로 duel-core.js에 돌린다(Node가 없는 환경에서는 건너뜀). */
    @Test
    void browserScoringMatchesServer() throws Exception {
        Process p;
        try {
            p = new ProcessBuilder("node", "src/test/resources/duel/duel-core.check.js",
                    Path.of("src/main/resources/static/js/duel-core.js").toAbsolutePath().toString(),
                    CASES.toAbsolutePath().toString()).redirectErrorStream(true).start();
        } catch (java.io.IOException e) {
            Assumptions.abort("node 없음");
            return;
        }
        assertThat(p.waitFor(20, TimeUnit.SECONDS)).isTrue();
        String out = new String(p.getInputStream().readAllBytes());
        assertThat(p.exitValue()).as(out).isZero();
    }

    @Test
    void scoreIsSmallerIsBetterAndDisplayUnitMatchesJudgeUnit() {
        // 0.243초와 0.2434초는 같은 1ms 점수 → 화면에 같게 보이면 판정도 동점
        assertThat(DuelRules.score(DuelGame.FIVE_SECONDS, null, List.of(new Tap(5243.4, 0))))
                .isEqualTo(DuelRules.score(DuelGame.FIVE_SECONDS, null, List.of(new Tap(5242.6, 0))));
        assertThat(DuelRules.timingError(500)).isZero();
        assertThat(DuelRules.timingError(2000)).isEqualTo(5000);
    }

    @Test
    void tooManyTapsAreNotScored() {
        List<Tap> taps = new ArrayList<>();
        for (int i = 0; i <= DuelRules.MAX_TAPS; i++) taps.add(new Tap(600 + i, 0));
        assertThat(DuelRules.score(DuelGame.REACTION, new Params(2000, List.of()), taps)).isEmpty();
    }

    @Test
    void bestIndividualRecordWinsRegardlessOfCheerCount() {
        var j = DuelRules.judge(List.of(new Entry("p1", "A", 300L), new Entry("p2", "A", 400L), new Entry("p3", "B", 120L)));
        assertThat(j.outcome()).isEqualTo(Outcome.WIN);
        assertThat(j.candidateId()).isEqualTo("B");
    }

    @Test
    void tieOnSameMenuWinsTieOnDifferentMenusIsTie() {
        assertThat(DuelRules.judge(List.of(new Entry("p1", "A", 100L), new Entry("p2", "A", 100L), new Entry("p3", "B", 200L))))
                .extracting(DuelRules.Judgement::outcome, DuelRules.Judgement::candidateId).containsExactly(Outcome.WIN, "A");
        var tie = DuelRules.judge(List.of(new Entry("p1", "A", 100L), new Entry("p2", "B", 100L), new Entry("p3", "C", 200L)));
        assertThat(tie.outcome()).isEqualTo(Outcome.TIE);
        assertThat(tie.tiedPlayers()).containsExactly("p1", "p2");
    }

    @Test
    void singleValidRecordWinsAndNoRecordAtAll() {
        assertThat(DuelRules.judge(List.of(new Entry("p1", "A", null), new Entry("p2", "B", 4000L))).candidateId()).isEqualTo("B");
        assertThat(DuelRules.judge(List.of(new Entry("p1", "A", null), new Entry("p2", "B", null))).outcome())
                .isEqualTo(Outcome.NO_RECORD);
    }
}
