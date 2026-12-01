package com.todaymeokkit.builder;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Menu Data Builder CLI (명세 §10). 웹 앱과 독립된 별도 프로그램.
 *
 * <pre>
 * data-builder --input data/raw.csv --rules data/rules --output-dir build/menu-builder [--apply]
 * </pre>
 *
 * 종료 코드: 0 성공, 2 입력/규칙 실패, 3 DB 적용 실패.
 * 처리 단계(TODO): 입력 검증 → 키 정규화 → 별칭 통합 → 분류/보류 → normalized.csv·review.csv·report.json
 * → (--apply) DB_URL/DB_USERNAME/DB_PASSWORD 로 단일 트랜잭션 upsert.
 */
public final class MenuDataBuilder {
    public static final int EXIT_OK = 0;
    public static final int EXIT_INPUT = 2;
    public static final int EXIT_DB = 3;

    record Options(Path input, Path rules, Path outputDir, boolean apply) {}

    public static void main(String[] args) {
        System.exit(run(args));
    }

    static int run(String[] args) {
        Options opts;
        try {
            opts = parse(args);
        } catch (IllegalArgumentException e) {
            System.err.println("error: " + e.getMessage());
            System.err.println("usage: data-builder --input <csv> --rules <dir> --output-dir <dir> [--apply]");
            return EXIT_INPUT;
        }
        if (!Files.isRegularFile(opts.input())) {
            System.err.println("error: input not found: " + opts.input());
            return EXIT_INPUT;
        }
        if (!Files.isDirectory(opts.rules())) {
            System.err.println("error: rules directory not found: " + opts.rules());
            return EXIT_INPUT;
        }
        System.out.println("TODO: 정제 파이프라인 미구현 (input=" + opts.input() + ", apply=" + opts.apply() + ")");
        return EXIT_OK;
    }

    static Options parse(String[] args) {
        Path input = null, rules = null, out = null;
        boolean apply = false;
        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--input" -> input = Path.of(value(args, ++i, "--input"));
                case "--rules" -> rules = Path.of(value(args, ++i, "--rules"));
                case "--output-dir" -> out = Path.of(value(args, ++i, "--output-dir"));
                case "--apply" -> apply = true;
                default -> throw new IllegalArgumentException("unknown option: " + args[i]);
            }
        }
        if (input == null || rules == null || out == null) {
            throw new IllegalArgumentException("--input, --rules, --output-dir are required");
        }
        return new Options(input, rules, out, apply);
    }

    private static String value(String[] args, int i, String name) {
        if (i >= args.length) throw new IllegalArgumentException(name + " needs a value");
        return args[i];
    }
}
