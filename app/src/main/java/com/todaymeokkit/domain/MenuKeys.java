package com.todaymeokkit.domain;

import java.text.Normalizer;
import java.util.Locale;

/**
 * 메뉴 이름 정규화 키 (명세 §5, §10).
 * NFKC → 앞뒤 공백 제거·반복 공백 1칸 → Locale.ROOT 소문자.
 * 별칭 매핑(돈까스→돈가스)은 이 키를 기준으로 menu_alias에서 찾는다.
 */
public final class MenuKeys {
    private MenuKeys() {}

    public static String normalize(String name) {
        if (name == null) {
            throw new IllegalArgumentException("name is null");
        }
        String nfkc = Normalizer.normalize(name, Normalizer.Form.NFKC);
        String collapsed = nfkc.strip().replaceAll("\\s+", " ");
        return collapsed.toLowerCase(Locale.ROOT);
    }
}
