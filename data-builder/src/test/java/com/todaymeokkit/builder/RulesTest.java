package com.todaymeokkit.builder;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RulesTest {
    @TempDir Path tmp;

    private String loadError(String file, String content) throws Exception {
        Path dir = Fixtures.rules(tmp.resolve("r" + System.nanoTime()));
        Fixtures.write(dir.resolve(file), content);
        return assertThrows(Rules.RuleException.class, () -> Rules.load(dir)).getMessage();
    }

    @Test
    void rejectsChainedOrCyclicOrDuplicateAliases() throws Exception {
        assertTrue(loadError("aliases.csv", "alias,canonical\n돈까스,돈가스\n돈가스,돈카츠\n").contains("연쇄"));
        assertTrue(loadError("aliases.csv", "alias,canonical\n가,나\n나,가\n").contains("연쇄"));
        assertTrue(loadError("aliases.csv", "alias,canonical\n돈까스,돈가스\n돈 까스,돈가스\n").contains("중복"));
        assertTrue(loadError("aliases.csv", "alias,canonical\n돈가스,돈가스\n").contains("자기 자신"));
    }

    @Test
    void rejectsBadRuleValues() throws Exception {
        assertTrue(loadError("exclude_rules.csv", "match,pattern,reason\nregex,커피,BEVERAGE\n").contains("match"));
        assertTrue(loadError("exclude_rules.csv", "match,pattern,reason\nexact,커피,DRINK\n").contains("사유"));
        assertTrue(loadError("category_rules.csv", "priority,match,pattern,category\n1,exact,피자,ITALIAN\n").contains("분류"));
        assertTrue(loadError("category_rules.csv", "priority,match,pattern,category\nx,exact,피자,WESTERN\n").contains("priority"));
        assertTrue(loadError("category_overrides.csv", "canonical_key,category\n피자,WESTERN\n피자,OTHER\n").contains("중복"));
    }

    @Test
    void versionChangesWithContentAndMissingFileFails() throws Exception {
        Path dir = Fixtures.rules(tmp.resolve("v"));
        String v1 = Rules.load(dir).version;
        Fixtures.write(dir.resolve("category_overrides.csv"), "canonical_key,category\n카레라이스,KOREAN\n");
        assertNotEquals(v1, Rules.load(dir).version);
        Files.delete(dir.resolve("aliases.csv"));
        assertThrows(Rules.RuleException.class, () -> Rules.load(dir));
    }
}
