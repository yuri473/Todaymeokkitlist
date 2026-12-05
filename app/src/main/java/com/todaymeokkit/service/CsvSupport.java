package com.todaymeokkit.service;

import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CharsetDecoder;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * RFC 4180 CSV 읽기·쓰기 (명세 §9). 외부 라이브러리 없이 필요한 만큼만.
 * - 읽기: UTF-8 엄격 디코딩(선택 BOM), 따옴표 필드, "" 이스케이프, CRLF/LF
 * - 쓰기: 필요할 때만 따옴표, 스프레드시트 수식 실행 방지
 */
public final class CsvSupport {
    private CsvSupport() {}

    /** 줄 번호(1부터, 헤더 포함)와 필드. */
    public record Row(int line, List<String> fields) {}

    public static final class CsvSyntaxException extends Exception {
        private final int line;
        public CsvSyntaxException(int line, String message) { super(message); this.line = line; }
        public int line() { return line; }
    }

    /** UTF-8로 엄격하게 디코딩. 잘못된 바이트가 있으면 그 줄 번호와 함께 실패. BOM은 제거. */
    public static String decodeUtf8(byte[] bytes) throws CsvSyntaxException {
        CharsetDecoder decoder = StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT);
        ByteBuffer in = ByteBuffer.wrap(bytes);
        try {
            String text = decoder.decode(in).toString();
            return text.startsWith("﻿") ? text.substring(1) : text;
        } catch (CharacterCodingException e) {
            // 실패 위치까지의 줄 수로 행 번호를 알려 준다
            int bad = findFirstMalformed(bytes);
            int line = 1;
            for (int i = 0; i < bad && i < bytes.length; i++) if (bytes[i] == '\n') line++;
            throw new CsvSyntaxException(line, "UTF-8 인코딩이 아니에요. 엑셀에서는 'CSV UTF-8'로 저장해 주세요.");
        }
    }

    private static int findFirstMalformed(byte[] bytes) {
        CharsetDecoder d = StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT);
        int lo = 0, hi = bytes.length;
        while (lo < hi) { // 디코딩 가능한 가장 긴 앞부분을 이분 탐색
            int mid = (lo + hi + 1) / 2;
            try {
                d.reset().decode(ByteBuffer.wrap(bytes, 0, mid));
                lo = mid;
            } catch (CharacterCodingException e) {
                hi = mid - 1;
            }
        }
        return lo;
    }

    /** RFC 4180 파싱. 빈 줄은 건너뛴다. */
    public static List<Row> parse(String text) throws CsvSyntaxException {
        List<Row> rows = new ArrayList<>();
        List<String> fields = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        int line = 1, rowStart = 1;
        boolean inQuotes = false, quotedField = false, afterQuote = false;
        int i = 0, n = text.length();
        while (i < n) {
            char c = text.charAt(i);
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < n && text.charAt(i + 1) == '"') { field.append('"'); i += 2; continue; }
                    inQuotes = false; afterQuote = true; i++; continue;
                }
                if (c == '\n') line++;
                field.append(c); i++; continue;
            }
            if (c == '"') {
                if (field.length() > 0 || afterQuote) throw new CsvSyntaxException(line, "따옴표 위치가 올바르지 않아요.");
                inQuotes = true; quotedField = true; i++; continue;
            }
            if (c == ',') {
                fields.add(field.toString()); field.setLength(0);
                quotedField = false; afterQuote = false; i++; continue;
            }
            if (c == '\r' || c == '\n') {
                fields.add(field.toString()); field.setLength(0);
                if (!(fields.size() == 1 && fields.get(0).isEmpty() && !quotedField)) rows.add(new Row(rowStart, List.copyOf(fields)));
                fields.clear(); quotedField = false; afterQuote = false;
                if (c == '\r' && i + 1 < n && text.charAt(i + 1) == '\n') i++;
                i++; line++; rowStart = line; continue;
            }
            if (afterQuote) throw new CsvSyntaxException(line, "닫는 따옴표 뒤에 글자가 있어요.");
            field.append(c); i++;
        }
        if (inQuotes) throw new CsvSyntaxException(rowStart, "따옴표가 닫히지 않았어요.");
        if (field.length() > 0 || !fields.isEmpty() || quotedField) {
            fields.add(field.toString());
            rows.add(new Row(rowStart, List.copyOf(fields)));
        }
        return rows;
    }

    /**
     * 셀 값 쓰기. 사용자 텍스트가 (선행 공백 뒤) = + - @ 또는 탭·개행으로 시작하면
     * 작은따옴표를 붙여 스프레드시트 수식으로 실행되지 않게 한다.
     */
    public static String cell(String value, boolean userText) {
        String v = value == null ? "" : value;
        if (userText) {
            String trimmed = v.stripLeading();
            boolean risky = !v.isEmpty() && (v.charAt(0) == '\t' || v.charAt(0) == '\r' || v.charAt(0) == '\n'
                    || (!trimmed.isEmpty() && "=+-@".indexOf(trimmed.charAt(0)) >= 0));
            if (risky) v = "'" + v;
        }
        if (v.contains(",") || v.contains("\"") || v.contains("\n") || v.contains("\r")) {
            v = "\"" + v.replace("\"", "\"\"") + "\"";
        }
        return v;
    }
}
