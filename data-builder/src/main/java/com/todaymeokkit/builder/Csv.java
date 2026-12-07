package com.todaymeokkit.builder;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.charset.*;
import java.nio.file.*;
import java.util.*;

/** RFC 4180 CSV 읽기·쓰기 (외부 라이브러리 없음). */
public final class Csv {
    private Csv() {}

    public record Row(int line, List<String> fields) {}

    public static final class SyntaxException extends Exception {
        public final int line;
        public SyntaxException(int line, String message) { super("line " + line + ": " + message); this.line = line; }
    }

    /** UTF-8(BOM 선택)로 엄격하게 읽는다. 잘못된 바이트가 있으면 실패. */
    public static String readUtf8Strict(Path file) throws IOException, SyntaxException {
        byte[] bytes = Files.readAllBytes(file);
        CharsetDecoder d = StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT);
        try {
            String s = d.decode(ByteBuffer.wrap(bytes)).toString();
            return s.startsWith("﻿") ? s.substring(1) : s;
        } catch (CharacterCodingException e) {
            throw new SyntaxException(1, "UTF-8이 아닌 파일입니다: " + file);
        }
    }

    public static List<Row> parse(String text) throws SyntaxException {
        List<Row> rows = new ArrayList<>();
        Reader r = new StringReader(text);
        try {
            Iterator<Row> it = iterate(r);
            while (it.hasNext()) rows.add(it.next());
        } catch (UncheckedSyntax e) {
            throw e.cause;
        }
        return rows;
    }

    static final class UncheckedSyntax extends RuntimeException {
        final SyntaxException cause;
        UncheckedSyntax(SyntaxException cause) { super(cause); this.cause = cause; }
    }

    /** 스트리밍 파서: 큰 원본(약 100MB)도 메모리에 다 올리지 않고 읽는다. 빈 줄은 건너뛴다. */
    public static Iterator<Row> iterate(Reader in) {
        PushbackReader r = new PushbackReader(in instanceof BufferedReader ? in : new BufferedReader(in, 1 << 16), 2);
        return new Iterator<>() {
            int line = 1;
            Row next;
            boolean done;

            @Override public boolean hasNext() {
                if (next == null && !done) next = read();
                return next != null;
            }

            @Override public Row next() {
                if (!hasNext()) throw new NoSuchElementException();
                Row r0 = next;
                next = null;
                return r0;
            }

            private Row read() {
                try {
                    while (true) {
                        int start = line;
                        List<String> fields = new ArrayList<>();
                        StringBuilder f = new StringBuilder();
                        boolean inQ = false, quoted = false, afterQ = false, any = false;
                        int c;
                        while ((c = r.read()) != -1) {
                            any = true;
                            char ch = (char) c;
                            if (inQ) {
                                if (ch == '"') {
                                    int n = r.read();
                                    if (n == '"') { f.append('"'); continue; }
                                    if (n != -1) r.unread(n);
                                    inQ = false; afterQ = true; continue;
                                }
                                if (ch == '\n') line++;
                                f.append(ch); continue;
                            }
                            if (ch == '"') {
                                if (f.length() > 0 || afterQ) throw new UncheckedSyntax(new SyntaxException(line, "따옴표 위치 오류"));
                                inQ = true; quoted = true; continue;
                            }
                            if (ch == ',') { fields.add(f.toString()); f.setLength(0); quoted = false; afterQ = false; continue; }
                            if (ch == '\r' || ch == '\n') {
                                if (ch == '\r') { int n = r.read(); if (n != '\n' && n != -1) r.unread(n); }
                                line++;
                                break;
                            }
                            if (afterQ) throw new UncheckedSyntax(new SyntaxException(line, "닫는 따옴표 뒤 문자"));
                            f.append(ch);
                        }
                        if (inQ) throw new UncheckedSyntax(new SyntaxException(start, "닫히지 않은 따옴표"));
                        if (!any) { done = true; return null; }
                        fields.add(f.toString());
                        if (fields.size() == 1 && fields.get(0).isEmpty() && !quoted) {
                            if (c == -1) { done = true; return null; }
                            continue; // 빈 줄
                        }
                        if (c == -1) done = true;
                        return new Row(start, List.copyOf(fields));
                    }
                } catch (IOException e) {
                    throw new UncheckedIOException(e);
                }
            }
        };
    }

    public static String cell(String v) {
        if (v == null) return "";
        if (v.contains(",") || v.contains("\"") || v.contains("\n") || v.contains("\r")) {
            return "\"" + v.replace("\"", "\"\"") + "\"";
        }
        return v;
    }

    public static String line(String... values) {
        StringJoiner j = new StringJoiner(",");
        for (String v : values) j.add(cell(v));
        return j.toString();
    }
}
