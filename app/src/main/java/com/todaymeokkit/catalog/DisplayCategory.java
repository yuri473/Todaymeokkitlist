package com.todaymeokkit.catalog;

import java.util.Arrays;

/**
 * 사용자에게 보이는 대분류 7개 (v1.1 명세 §6.2). 표시 순서 = 선언 순서.
 * 기존 MenuCategory(5분류)는 과거 기록·CSV 호환용으로 그대로 둔다.
 * 카탈로그 TSV에는 한국어 라벨(한식, 치킨·버거 …)로 들어 있다.
 */
public enum DisplayCategory {
    KOREAN("한식", "Korean"),
    CHINESE("중식", "Chinese"),
    JAPANESE("일식", "Japanese"),
    WESTERN("양식", "Western"),
    BUNSIK("분식", "Snack food"),
    CHICKEN_BURGER("치킨·버거", "Chicken & burgers"),
    OTHER("기타", "Other");

    private final String labelKo;
    private final String labelEn;

    DisplayCategory(String labelKo, String labelEn) {
        this.labelKo = labelKo;
        this.labelEn = labelEn;
    }

    public String labelKo() { return labelKo; }
    public String labelEn() { return labelEn; }

    /** TSV의 한국어 라벨 또는 enum 이름을 받는다. 모르는 값이면 예외. */
    public static DisplayCategory parse(String value) {
        return Arrays.stream(values())
                .filter(c -> c.labelKo.equals(value) || c.name().equals(value))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("unknown display category: " + value));
    }
}
