package com.todaymeokkit.domain;

import java.text.Normalizer;

/** 사용자 입력 텍스트 공통 규칙: NFC, 앞뒤 공백 제거, 제어문자 금지, 코드포인트 길이 (명세 §8). */
public final class TextRules {
    public static final int NICKNAME_MIN = 2, NICKNAME_MAX = 20;
    public static final int TITLE_MIN = 2, TITLE_MAX = 40;

    private TextRules() {}

    /** 정리된 문자열을 돌려준다. 규칙 위반이면 null. */
    public static String clean(String raw, int min, int max) {
        if (raw == null) return null;
        String s = Normalizer.normalize(raw, Normalizer.Form.NFC).strip();
        if (s.codePoints().anyMatch(cp -> Character.getType(cp) == Character.CONTROL
                || Character.getType(cp) == Character.FORMAT
                || cp == 0x2028 || cp == 0x2029)) {
            return null;
        }
        int len = s.codePointCount(0, s.length());
        return (len < min || len > max) ? null : s;
    }
}
