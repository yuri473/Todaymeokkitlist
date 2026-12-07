package com.todaymeokkit.builder;

import java.text.Normalizer;
import java.util.Locale;

/** 음식명 정규화 (명세 §10-2). 앱의 MenuKeys(NFKC·공백 압축·소문자)와 같은 규칙 + 비교용 공백 제거. */
public final class Names {
    private Names() {}

    /** 표시용: NFKC, 앞뒤 공백 제거, 반복 공백 1칸. 글자 자체는 바꾸지 않는다. */
    public static String display(String raw) {
        if (raw == null) return "";
        String s = Normalizer.normalize(raw, Normalizer.Form.NFKC).replace("﻿", "");
        return s.strip().replaceAll("\\s+", " ");
    }

    /**
     * 비교·DB용 키: display + Locale.ROOT 소문자 + 공백 제거.
     * '김치 볶음밥'과 '김치볶음밥'처럼 공백만 다른 표기는 같은 키가 된다(확실한 중복).
     * 글자가 하나라도 다르면('치즈돈가스'와 '돈가스') 다른 키다.
     */
    public static String key(String raw) {
        return display(raw).toLowerCase(Locale.ROOT).replace(" ", "");
    }
}
