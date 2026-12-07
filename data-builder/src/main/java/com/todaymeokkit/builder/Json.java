package com.todaymeokkit.builder;

import java.util.*;

/** 리포트용 최소 JSON 작성기 (Map·List·String·Number·Boolean·null). */
final class Json {
    private Json() {}

    static String write(Object v) {
        StringBuilder sb = new StringBuilder();
        write(sb, v, 0);
        return sb.append('\n').toString();
    }

    private static void write(StringBuilder sb, Object v, int indent) {
        if (v == null) sb.append("null");
        else if (v instanceof String s) str(sb, s);
        else if (v instanceof Number || v instanceof Boolean) sb.append(v);
        else if (v instanceof Map<?, ?> m) {
            if (m.isEmpty()) { sb.append("{}"); return; }
            sb.append("{\n");
            Iterator<? extends Map.Entry<?, ?>> it = m.entrySet().iterator();
            while (it.hasNext()) {
                var e = it.next();
                pad(sb, indent + 1); str(sb, String.valueOf(e.getKey())); sb.append(": ");
                write(sb, e.getValue(), indent + 1);
                if (it.hasNext()) sb.append(',');
                sb.append('\n');
            }
            pad(sb, indent); sb.append('}');
        } else if (v instanceof Collection<?> c) {
            if (c.isEmpty()) { sb.append("[]"); return; }
            boolean simple = c.stream().allMatch(x -> x == null || x instanceof String || x instanceof Number);
            if (simple) {
                sb.append('[');
                Iterator<?> it = c.iterator();
                while (it.hasNext()) { write(sb, it.next(), indent); if (it.hasNext()) sb.append(", "); }
                sb.append(']');
                return;
            }
            sb.append("[\n");
            Iterator<?> it = c.iterator();
            while (it.hasNext()) {
                pad(sb, indent + 1); write(sb, it.next(), indent + 1);
                if (it.hasNext()) sb.append(',');
                sb.append('\n');
            }
            pad(sb, indent); sb.append(']');
        } else str(sb, String.valueOf(v));
    }

    private static void pad(StringBuilder sb, int n) { sb.append("  ".repeat(n)); }

    private static void str(StringBuilder sb, String s) {
        sb.append('"');
        for (char ch : s.toCharArray()) {
            switch (ch) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> { if (ch < 0x20) sb.append(String.format("\\u%04x", (int) ch)); else sb.append(ch); }
            }
        }
        sb.append('"');
    }

    /** 중간 CSV 옆의 어댑터 메타(JSON)에서 숫자·문자열 값만 꺼낸다(단순 형식 전용). */
    static Map<String, String> readFlat(String json) {
        Map<String, String> out = new LinkedHashMap<>();
        var m = java.util.regex.Pattern.compile("\"([^\"]+)\"\\s*:\\s*(\"((?:[^\"\\\\]|\\\\.)*)\"|-?[0-9]+)").matcher(json);
        while (m.find()) out.put(m.group(1), m.group(3) != null ? m.group(3) : m.group(2));
        return out;
    }
}
