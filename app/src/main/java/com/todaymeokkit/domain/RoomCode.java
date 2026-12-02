package com.todaymeokkit.domain;

import java.security.SecureRandom;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

/** 방 코드: 80비트 난수를 Crockford Base32 16자로 표현 (명세 §4). */
public final class RoomCode {
    private static final char[] ALPHABET = "0123456789ABCDEFGHJKMNPQRSTVWXYZ".toCharArray();
    private static final Pattern VALID = Pattern.compile("[0-9A-HJKMNP-TV-Z]{16}");
    private static final SecureRandom RANDOM = new SecureRandom();

    private RoomCode() {}

    public static String generate() {
        byte[] bytes = new byte[10]; // 80 bit
        RANDOM.nextBytes(bytes);
        StringBuilder sb = new StringBuilder(16);
        int buffer = 0, bits = 0;
        for (byte b : bytes) {
            buffer = (buffer << 8) | (b & 0xff);
            bits += 8;
            while (bits >= 5) {
                sb.append(ALPHABET[(buffer >> (bits - 5)) & 31]);
                bits -= 5;
            }
        }
        return sb.toString();
    }

    public static boolean isValid(String code) {
        return code != null && VALID.matcher(code).matches();
    }

    /**
     * 사용자가 붙여 넣은 초대 링크나 코드를 정규 코드로 바꾼다.
     * 링크의 마지막 경로, 대소문자·하이픈·공백, Crockford 혼동 문자(O→0, I/L→1)를 허용한다.
     */
    public static Optional<String> parse(String input) {
        if (input == null) return Optional.empty();
        String s = input.strip();
        int q = s.indexOf('?');
        if (q >= 0) s = s.substring(0, q);
        while (s.endsWith("/")) s = s.substring(0, s.length() - 1);
        int slash = s.lastIndexOf('/');
        if (slash >= 0) s = s.substring(slash + 1);
        s = s.replace("-", "").replace(" ", "").toUpperCase(Locale.ROOT)
                .replace('O', '0').replace('I', '1').replace('L', '1');
        return isValid(s) ? Optional.of(s) : Optional.empty();
    }
}
