package com.todaymeokkit.builder;

import java.io.IOException;
import java.nio.file.*;
import java.sql.Connection;
import java.sql.DriverManager;
import java.util.*;

/**
 * Menu Data Builder CLI (명세 §10). 웹 앱과 독립된 별도 프로그램.
 *
 * <pre>
 * data-builder fetch --out data/source/전국통합식품영양성분정보표준데이터.csv
 * data-builder adapt --format mfds-nutri-std --input &lt;원본.csv|.csv.gz&gt; --output data/raw.csv
 * data-builder --input data/raw.csv --rules data/rules --output-dir build/menu-builder [--apply]
 * data-builder catalog --catalog data/catalog --output-dir build/catalog [--apply]
 * </pre>
 *
 * 종료 코드: 0 성공(검수 행이 있어도 정상), 2 입력/규칙 실패, 3 DB 적용 실패.
 */
public final class MenuDataBuilder {
    public static final int EXIT_OK = 0;
    public static final int EXIT_INPUT = 2;
    public static final int EXIT_DB = 3;
    static final long MAX_BYTES = 20L * 1024 * 1024;
    static final int MAX_ROWS = 100_000;

    record Options(Path input, Path rules, Path outputDir, boolean apply) {}

    public static void main(String[] args) {
        System.exit(run(args));
    }

    static int run(String[] args) {
        if (args.length > 0 && args[0].equals("fetch")) return fetch(Arrays.copyOfRange(args, 1, args.length));
        if (args.length > 0 && args[0].equals("adapt")) return adapt(Arrays.copyOfRange(args, 1, args.length));
        if (args.length > 0 && args[0].equals("catalog")) return CatalogCommand.run(Arrays.copyOfRange(args, 1, args.length), System.getenv());
        Options opts;
        try {
            opts = parse(args);
        } catch (IllegalArgumentException e) {
            System.err.println("error: " + e.getMessage());
            usage();
            return EXIT_INPUT;
        }
        return build(opts, System.getenv());
    }

    static int build(Options opts, Map<String, String> env) {
        // 1) 입력·규칙 검증
        Rules rules;
        List<Pipeline.Input> rows;
        String inputSha;
        try {
            rules = Rules.load(opts.rules());
            rows = readInput(opts.input());
            inputSha = MfdsAdapter.sha256(opts.input());
        } catch (Rules.RuleException | Csv.SyntaxException | IOException e) {
            System.err.println("error: " + e.getMessage());
            return EXIT_INPUT;
        }
        Map<String, String> upstream = upstreamMeta(opts.input());

        // 2) 정제
        Pipeline.Result result = Pipeline.run(rows, rules);
        if (!result.invariantHolds()) {
            System.err.println("internal error: 행 수 검산 실패");
            return EXIT_INPUT;
        }

        // 3) 파일 출력 (DB 적용 전, 실패해도 남는다)
        try {
            Reports.writeAll(opts.outputDir(), result, rules, inputSha, upstream, null,
                    opts.apply() ? "적용 시작 전" : "파일만 출력 (--apply 없음)");
        } catch (IOException e) {
            System.err.println("error: 출력 실패 " + e.getMessage());
            return EXIT_INPUT;
        }
        printSummary(result);
        if (!opts.apply()) return EXIT_OK;

        // 4) DB 적용
        String url = env.get("DB_URL");
        if (url == null || url.isBlank()) {
            System.err.println("error: --apply에는 DB_URL, DB_USERNAME, DB_PASSWORD 환경변수가 필요합니다");
            writeQuietly(opts, result, rules, inputSha, upstream, null, "실패: DB 환경변수 없음");
            return EXIT_DB;
        }
        try (Connection c = DriverManager.getConnection(url, env.getOrDefault("DB_USERNAME", ""), env.getOrDefault("DB_PASSWORD", ""))) {
            DbApplier.Summary s = DbApplier.apply(c, result, rules);
            Reports.writeAll(opts.outputDir(), result, rules, inputSha, upstream, s, "성공");
            System.out.printf("db: inserted=%d updated=%d unchanged=%d matchedDefault=%d catalogManaged=%d insertedInactive=%d aliasInserted=%d aliasUnchanged=%d aliasSkipped=%d%n",
                    s.inserted(), s.updated(), s.unchanged(), s.matchedDefault(), s.catalogManaged(), s.insertedInactive(), s.aliasInserted(), s.aliasUnchanged(), s.aliasSkipped().size());
            return EXIT_OK;
        } catch (Exception e) {
            System.err.println("error: DB 적용 실패, 롤백했습니다: " + e.getMessage());
            writeQuietly(opts, result, rules, inputSha, upstream, null, "실패(롤백): " + e.getMessage());
            return EXIT_DB;
        }
    }

    private static void writeQuietly(Options o, Pipeline.Result r, Rules rules, String sha, Map<String, String> up,
                                     DbApplier.Summary s, String status) {
        try {
            Reports.writeAll(o.outputDir(), r, rules, sha, up, s, status);
        } catch (IOException ignored) {
            // 리포트 갱신 실패는 종료 코드로 이미 알린다
        }
    }

    static List<Pipeline.Input> readInput(Path input) throws IOException, Csv.SyntaxException {
        if (!Files.isRegularFile(input)) throw new IOException("입력 파일이 없습니다: " + input);
        if (Files.size(input) > MAX_BYTES) throw new Csv.SyntaxException(1, "입력이 20MiB를 넘습니다");
        List<Csv.Row> rows = Csv.parse(Csv.readUtf8Strict(input));
        if (rows.isEmpty() || !rows.get(0).fields().equals(List.of("source_id", "raw_name", "category_hint"))) {
            throw new Csv.SyntaxException(1, "헤더는 source_id,raw_name,category_hint 여야 합니다");
        }
        if (rows.size() - 1 > MAX_ROWS) throw new Csv.SyntaxException(1, "입력이 100,000행을 넘습니다");
        List<Pipeline.Input> out = new ArrayList<>();
        Set<String> ids = new HashSet<>();
        for (Csv.Row r : rows.subList(1, rows.size())) {
            if (r.fields().size() != 3) throw new Csv.SyntaxException(r.line(), "열은 3개여야 합니다");
            String id = r.fields().get(0).strip();
            if (id.isEmpty()) throw new Csv.SyntaxException(r.line(), "source_id가 비어 있습니다");
            if (!ids.add(id)) throw new Csv.SyntaxException(r.line(), "중복 source_id: " + id);
            out.add(new Pipeline.Input(id, r.fields().get(1), r.fields().get(2), r.line()));
        }
        return out;
    }

    /** adapt가 남긴 원천 메타(중간 CSV 옆 *.meta.json). 없으면 빈 값. */
    static Map<String, String> upstreamMeta(Path input) {
        Path meta = input.resolveSibling(input.getFileName() + ".meta.json");
        try {
            return Files.exists(meta) ? Json.readFlat(Files.readString(meta)) : Map.of();
        } catch (IOException e) {
            return Map.of();
        }
    }

    private static int adapt(String[] args) {
        Map<String, String> o = flags(args, Set.of("--format", "--input", "--output"));
        if (o == null || !MfdsAdapter.FORMAT.equals(o.get("--format")) || o.get("--input") == null || o.get("--output") == null) {
            System.err.println("usage: data-builder adapt --format " + MfdsAdapter.FORMAT + " --input <원본.csv|.csv.gz> --output <raw.csv>");
            return EXIT_INPUT;
        }
        try {
            Path in = Path.of(o.get("--input")), out = Path.of(o.get("--output"));
            MfdsAdapter.Result r = MfdsAdapter.adapt(in, out);
            Map<String, Object> meta = new LinkedHashMap<>();
            meta.put("format", MfdsAdapter.FORMAT);
            meta.put("sourceFile", in.getFileName().toString());
            meta.put("sourceSha256", r.sha256());
            meta.put("sourceEncoding", r.encoding());
            meta.put("sourceColumns", r.header().size());
            meta.put("sourceRows", r.inputRows());
            meta.put("excludedProcessedFood", r.excludedProcessed());
            meta.put("keptFoodRows", r.keptFood());
            Reports.atomic(out.resolveSibling(out.getFileName() + ".meta.json"), Json.write(meta));
            System.out.printf("adapt: source rows=%d, 가공식품 제외=%d, 음식 → 중간 CSV=%d (%s, sha256=%s)%n",
                    r.inputRows(), r.excludedProcessed(), r.keptFood(), r.encoding(), r.sha256());
            return EXIT_OK;
        } catch (Csv.SyntaxException | IOException e) {
            System.err.println("error: " + e.getMessage());
            return EXIT_INPUT;
        }
    }

    private static int fetch(String[] args) {
        Map<String, String> o = flags(args, Set.of("--out", "--file-id"));
        if (o == null || o.get("--out") == null) {
            System.err.println("usage: data-builder fetch --out <파일> [--file-id " + Fetcher.DEFAULT_FILE_ID + "]");
            return EXIT_INPUT;
        }
        try {
            Fetcher.fetch(Path.of(o.get("--out")), o.getOrDefault("--file-id", Fetcher.DEFAULT_FILE_ID));
            return EXIT_OK;
        } catch (IOException e) {
            System.err.println("error: " + e.getMessage());
            return EXIT_INPUT;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return EXIT_INPUT;
        }
    }

    private static void printSummary(Pipeline.Result r) {
        System.out.printf("input=%d excluded=%d held=%d menus=%d merged=%d similarNotes=%d%n",
                r.input, r.excluded, r.heldRows, r.menus.size(), r.merged, r.similar.size());
        System.out.println("excluded by reason: " + r.excludedByReason);
        System.out.println("held by reason: " + r.heldByReason);
        System.out.println("categories: " + r.categoryCounts);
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

    private static Map<String, String> flags(String[] args, Set<String> allowed) {
        Map<String, String> m = new HashMap<>();
        for (int i = 0; i < args.length; i += 2) {
            if (!allowed.contains(args[i]) || i + 1 >= args.length) return null;
            m.put(args[i], args[i + 1]);
        }
        return m;
    }

    private static String value(String[] args, int i, String name) {
        if (i >= args.length) throw new IllegalArgumentException(name + " needs a value");
        return args[i];
    }

    private static void usage() {
        System.err.println("usage: data-builder --input <raw.csv> --rules <dir> --output-dir <dir> [--apply]");
        System.err.println("       data-builder adapt --format " + MfdsAdapter.FORMAT + " --input <원본> --output <raw.csv>");
        System.err.println("       data-builder fetch --out <파일>");
        System.err.println("       " + CatalogCommand.USAGE);
    }
}
