package com.todaymeokkit.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/**
 * B3 영어 모드 QA: 한국어·영어 메시지가 같은 키와 같은 자리표시자({n}, {0} …)를 갖는지.
 * 예외: 추천 그룹 제목·설명(js.rec.title.* / js.rec.explain.*)은 한국어는 서버 문장을 쓰고 영어만 키로 만든다(room.js groupTitle).
 */
class MessagesParityTest {
    private static final Pattern VARS = Pattern.compile("\\{([A-Za-z0-9_]+)}");

    private static Properties load(String name) throws Exception {
        Properties p = new Properties();
        try (var in = MessagesParityTest.class.getResourceAsStream("/" + name)) {
            p.load(new InputStreamReader(in, StandardCharsets.UTF_8));
        }
        return p;
    }

    private static Set<String> vars(String text) {
        Set<String> out = new TreeSet<>();
        Matcher m = VARS.matcher(text);
        while (m.find()) out.add(m.group(1));
        return out;
    }

    @Test
    void koreanAndEnglishHaveTheSameKeysAndPlaceholders() throws Exception {
        Properties ko = load("messages.properties");
        Properties en = load("messages_en.properties");

        Set<String> onlyKo = new TreeSet<>(ko.stringPropertyNames());
        onlyKo.removeAll(en.stringPropertyNames());
        assertThat(onlyKo).as("영어 번역이 없는 키").isEmpty();

        Set<String> onlyEn = new TreeSet<>(en.stringPropertyNames());
        onlyEn.removeAll(ko.stringPropertyNames());
        onlyEn.removeIf(k -> k.startsWith("js.rec.title.") || k.startsWith("js.rec.explain."));
        assertThat(onlyEn).as("한국어가 없는 키").isEmpty();

        for (String k : ko.stringPropertyNames()) {
            assertThat(vars(en.getProperty(k))).as("자리표시자 " + k).isEqualTo(vars(ko.getProperty(k)));
            assertThat(en.getProperty(k)).as("빈 번역 " + k).isNotBlank();
        }
    }
}
