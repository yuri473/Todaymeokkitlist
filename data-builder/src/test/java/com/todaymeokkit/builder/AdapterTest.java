package com.todaymeokkit.builder;

import static org.junit.jupiter.api.Assertions.*;

import java.io.OutputStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.zip.GZIPOutputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** 원천 형식(합성 3행): 포털 원본(UTF-8 BOM)·화면 다운로드(EUC-KR)·gzip 모두 같은 결과. */
class AdapterTest {
    static final String SOURCE = "식품코드,식품명,데이터구분코드,데이터구분명,에너지(kcal)\n"
            + "P1,\"과자, 맛있는\",P,가공식품,500\n"
            + "D1,김치찌개_참치,D,음식,120\n"
            + "D2,\"돈까스\",D,음식,300\n";

    @TempDir Path tmp;

    private String run(Path in) throws Exception {
        Path out = tmp.resolve("raw-" + System.nanoTime() + ".csv");
        MfdsAdapter.Result r = MfdsAdapter.adapt(in, out);
        assertEquals(3, r.inputRows());
        assertEquals(1, r.excludedProcessed());
        assertEquals(2, r.keptFood());
        return Files.readString(out);
    }

    @Test
    void utf8BomEucKrAndGzipGiveSameIntermediateCsv() throws Exception {
        Path utf8 = tmp.resolve("a.csv");
        Files.write(utf8, ("﻿" + SOURCE).getBytes(StandardCharsets.UTF_8));
        Path euc = tmp.resolve("b.csv");
        Files.write(euc, SOURCE.getBytes(Charset.forName("x-windows-949")));
        Path gz = tmp.resolve("c.csv.gz");
        try (OutputStream o = new GZIPOutputStream(Files.newOutputStream(gz))) { o.write(SOURCE.getBytes(StandardCharsets.UTF_8)); }

        String expected = "source_id,raw_name,category_hint\nD1,김치찌개_참치,음식\nD2,돈까스,음식\n";
        assertEquals(expected, run(utf8));
        assertEquals(expected, run(euc));
        assertEquals(expected, run(gz));
    }

    @Test
    void rejectsChangedSourceFormat() throws Exception {
        Path noHeader = tmp.resolve("x.csv");
        Files.writeString(noHeader, "코드,이름\n1,김밥\n");
        assertThrows(Csv.SyntaxException.class, () -> MfdsAdapter.adapt(noHeader, tmp.resolve("o1.csv")));
        Path unknownType = tmp.resolve("y.csv");
        Files.writeString(unknownType, "식품코드,식품명,데이터구분명\n1,김밥,원재료성식품\n");
        assertThrows(Csv.SyntaxException.class, () -> MfdsAdapter.adapt(unknownType, tmp.resolve("o2.csv")));
        Path dup = tmp.resolve("z.csv");
        Files.writeString(dup, "식품코드,식품명,데이터구분명\n1,김밥,음식\n1,라면,음식\n");
        assertThrows(Csv.SyntaxException.class, () -> MfdsAdapter.adapt(dup, tmp.resolve("o3.csv")));
    }
}
