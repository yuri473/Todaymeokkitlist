package com.todaymeokkit.web;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

/**
 * 서버 메시지 번역 (명세 §9: 오류·입장·게임 포함 영어 UI).
 * gettext처럼 한국어 원문을 키로 쓰는 카탈로그(i18n/server-en.tsv). 숫자·이름이 들어간 문장은 {0} 자리로 맞춘다.
 * 서비스 코드는 한국어 원문을 그대로 던지고, 응답을 만들 때 한 곳에서만 번역한다.
 * 카탈로그에 없는 문장은 원문을 그대로 돌려준다(테스트가 누락을 잡는다).
 */
@Component
public class ServerText {
    private final Map<String, String> exact = new HashMap<>();
    private final List<Map.Entry<Pattern, String>> patterns = new ArrayList<>();

    public ServerText() throws IOException {
        try (BufferedReader r = new BufferedReader(new InputStreamReader(
                new ClassPathResource("i18n/server-en.tsv").getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = r.readLine()) != null) {
                if (line.isBlank() || line.startsWith("#")) continue;
                int tab = line.indexOf('\t');
                if (tab < 0) throw new IllegalStateException("server-en.tsv: 탭이 없는 줄: " + line);
                String ko = line.substring(0, tab), en = line.substring(tab + 1);
                if (ko.contains("{0}")) {
                    String regex = "^" + Pattern.quote(ko).replace("{0}", "\\E(.+?)\\Q").replace("{1}", "\\E(.+?)\\Q") + "$";
                    patterns.add(Map.entry(Pattern.compile(regex), en));
                } else {
                    exact.put(ko, en);
                }
            }
        }
    }

    public String translate(String message, Locale locale) {
        if (message == null || locale == null || !"en".equals(locale.getLanguage())) return message;
        String hit = exact.get(message);
        if (hit != null) return hit;
        for (var e : patterns) {
            Matcher m = e.getKey().matcher(message);
            if (m.matches()) {
                String out = e.getValue();
                for (int i = 1; i <= m.groupCount(); i++) out = out.replace("{" + (i - 1) + "}", m.group(i));
                return out;
            }
        }
        return message;
    }

    public Map<String, String> translate(Map<String, String> fields, Locale locale) {
        if (fields == null || fields.isEmpty()) return fields;
        Map<String, String> out = new LinkedHashMap<>();
        fields.forEach((k, v) -> out.put(k, translate(v, locale)));
        return out;
    }

    /** 카탈로그의 한국어 원문 수 (테스트용). */
    int size() {
        return exact.size() + patterns.size();
    }
}
