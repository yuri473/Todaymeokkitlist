package com.todaymeokkit.web;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Locale;
import java.util.Map;
import java.util.ResourceBundle;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/**
 * JS 문자열 사전: messages*.properties 의 "js." 키를 JSON으로 화면에 넣는다.
 * Thymeleaf와 JS가 같은 언어를 쓰게 한다 (명세 §9). CSP 때문에 인라인 스크립트 대신 JSON 데이터 블록을 쓴다.
 */
@Component
@ControllerAdvice(basePackages = "com.todaymeokkit.web")
public class JsMessages {
    private static final ResourceBundle.Control NO_FALLBACK =
            ResourceBundle.Control.getNoFallbackControl(ResourceBundle.Control.FORMAT_PROPERTIES);
    private final ObjectMapper mapper;
    private final Map<String, String> cache = new ConcurrentHashMap<>();

    public JsMessages(ObjectMapper mapper) {
        this.mapper = mapper;
    }

    @ModelAttribute("jsMessages")
    public String jsMessages(Locale locale) {
        String lang = "en".equals(locale.getLanguage()) ? "en" : "ko";
        return cache.computeIfAbsent(lang, this::build);
    }

    private String build(String lang) {
        ResourceBundle bundle = ResourceBundle.getBundle("messages",
                "en".equals(lang) ? Locale.ENGLISH : Locale.ROOT, NO_FALLBACK);
        Map<String, String> out = new TreeMap<>();
        for (String key : bundle.keySet()) {
            if (key.startsWith("js.")) out.put(key.substring(3), bundle.getString(key));
        }
        try {
            // </script> 탈출 방지
            return mapper.writeValueAsString(out).replace("<", "\\u003c");
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }
}
