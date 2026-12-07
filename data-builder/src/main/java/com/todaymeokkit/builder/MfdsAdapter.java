package com.todaymeokkit.builder;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.charset.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.GZIPInputStream;

/**
 * 원천 포맷 어댑터: 식품의약품안전처 「전국통합식품영양성분정보표준데이터」 CSV → 중간 CSV
 * (source_id,raw_name,category_hint). 명세 §10-1.
 *
 * <ul>
 *   <li>입력: 포털 원본 파일(UTF-8 BOM) 또는 포털 화면 다운로드(EUC-KR), .csv 또는 .csv.gz</li>
 *   <li>사용 필드: 식품코드 → source_id, 식품명 → raw_name, 데이터구분명 → category_hint</li>
 *   <li>제공기관 분류 '데이터구분명'이 '음식'인 행만 넘긴다. '가공식품'(포장 제품)은 식사 메뉴가 아니므로
 *       여기서 제외하고 건수를 기록한다. 그 외 값은 실패로 처리한다(원천 형식이 바뀐 것).</li>
 *   <li>값은 바꾸지 않는다. 영양 정보는 메뉴 DB에 쓰지 않으므로 옮기지 않는다.</li>
 * </ul>
 */
public final class MfdsAdapter {
    public static final String FORMAT = "mfds-nutri-std";
    static final List<String> REQUIRED = List.of("식품코드", "식품명", "데이터구분명");

    public record Result(long inputRows, long keptFood, long excludedProcessed, String encoding, String sha256,
                         List<String> header) {}

    public static Result adapt(Path input, Path output) throws IOException, Csv.SyntaxException {
        byte[] head = readHead(input, 1 << 16);
        Charset cs = detect(head);
        String sha = contentSha256(input); // .gz여도 압축을 푼 CSV 기준 → 포털 원본 파일의 SHA-256과 같다
        long total = 0, kept = 0, processed = 0;
        Path tmp = output.resolveSibling(output.getFileName() + ".tmp");
        Files.createDirectories(output.toAbsolutePath().getParent());
        List<String> header;
        try (Reader in = new InputStreamReader(open(input), cs);
             BufferedWriter out = Files.newBufferedWriter(tmp, StandardCharsets.UTF_8)) {
            Iterator<Csv.Row> it = Csv.iterate(in);
            if (!it.hasNext()) throw new Csv.SyntaxException(1, "빈 파일");
            header = it.next().fields().stream().map(h -> h.replace("﻿", "").strip()).toList();
            Map<String, Integer> idx = new HashMap<>();
            for (int i = 0; i < header.size(); i++) idx.put(header.get(i), i);
            for (String req : REQUIRED) {
                if (!idx.containsKey(req)) throw new Csv.SyntaxException(1, "필수 헤더 없음: " + req + " (실제: " + header + ")");
            }
            int cCode = idx.get("식품코드"), cName = idx.get("식품명"), cType = idx.get("데이터구분명");
            out.write("source_id,raw_name,category_hint\n");
            Set<String> seen = new HashSet<>();
            while (it.hasNext()) {
                Csv.Row row = it.next();
                total++;
                if (row.fields().size() != header.size()) {
                    throw new Csv.SyntaxException(row.line(), "열 개수 " + row.fields().size() + " (헤더 " + header.size() + ")");
                }
                String type = row.fields().get(cType).strip();
                if ("가공식품".equals(type)) { processed++; continue; }
                if (!"음식".equals(type)) throw new Csv.SyntaxException(row.line(), "알 수 없는 데이터구분명: " + type);
                String code = row.fields().get(cCode).strip();
                if (!seen.add(code)) throw new Csv.SyntaxException(row.line(), "중복 식품코드: " + code);
                out.write(Csv.line(code, row.fields().get(cName), type));
                out.write('\n');
                kept++;
            }
        }
        Files.move(tmp, output, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        return new Result(total, kept, processed, cs.name(), sha, header);
    }

    static InputStream open(Path p) throws IOException {
        InputStream in = new BufferedInputStream(Files.newInputStream(p), 1 << 16);
        return p.getFileName().toString().endsWith(".gz") ? new GZIPInputStream(in, 1 << 16) : in;
    }

    private static byte[] readHead(Path p, int n) throws IOException {
        try (InputStream in = open(p)) {
            return in.readNBytes(n);
        }
    }

    /** 앞부분이 UTF-8로 엄격하게 읽히면 UTF-8, 아니면 포털 화면 다운로드 형식인 EUC-KR(CP949). */
    static Charset detect(byte[] head) {
        CharsetDecoder d = StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT);
        // 잘린 마지막 글자는 무시하도록 끝 3바이트를 뺀다
        int len = Math.max(0, head.length - 3);
        try {
            d.decode(ByteBuffer.wrap(head, 0, len));
            return StandardCharsets.UTF_8;
        } catch (CharacterCodingException e) {
            return Charset.forName("x-windows-949");
        }
    }

    static String contentSha256(Path p) throws IOException {
        var sha = Rules.sha256();
        try (InputStream in = open(p)) {
            byte[] buf = new byte[1 << 16];
            int n;
            while ((n = in.read(buf)) > 0) sha.update(buf, 0, n);
        }
        return HexFormat.of().formatHex(sha.digest());
    }

    static String sha256(Path p) throws IOException {
        var sha = Rules.sha256();
        try (InputStream in = Files.newInputStream(p)) {
            byte[] buf = new byte[1 << 16];
            int n;
            while ((n = in.read(buf)) > 0) sha.update(buf, 0, n);
        }
        return HexFormat.of().formatHex(sha.digest());
    }
}
