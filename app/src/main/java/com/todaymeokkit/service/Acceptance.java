package com.todaymeokkit.service;

import java.util.*;
import java.util.function.Function;

/**
 * 재추천 최종 수용 판정 (명세 §10.6). reference/integration_lab_v0.5/flow.py acceptance를 옮겼다.
 * N은 방 시작 때 고정된 전체 참가자이고 응답자로 줄이지 않는다. 실제 제출된 선택 ID만 센다.
 * 1표 이상인 후보를 (수용 인원 내림차순, 한국어 이름, 키) 순으로 줄 세우고,
 * 전원 수용이 있으면 그중 앞 2개, 없으면 상위 2개. 0표 후보로 채우지 않는다. 추천 점수는 쓰지 않는다.
 * 이름 순서는 표시 언어와 무관하게 같은 판정이 나오도록 한국어 이름 스냅샷으로 정한다 ([개발] 결정).
 */
public final class Acceptance {
    private Acceptance() {}

    public enum Status { UNANIMOUS, PARTIAL, FAILED }

    /** counts: 후보 전부의 수용 인원(0 포함, 후보 순서). */
    public record Result(Status status, List<Long> selected, int members, int submitted, Map<Long, Integer> counts) {}

    /**
     * @param candidates 추천 카드 ID (중복 없음)
     * @param votes      제출한 사람별 고른 ID (0개 제출 포함, 무응답은 없음)
     * @param name       한국어 이름 스냅샷
     * @param key        이름이 같을 때의 안정 키
     */
    public static Result decide(List<Long> candidates, Map<Long, List<Long>> votes, int members,
                                Function<Long, String> name, Function<Long, String> key) {
        if (candidates.size() != new HashSet<>(candidates).size()) throw new IllegalArgumentException("duplicate candidate");
        Set<Long> allowed = new HashSet<>(candidates);
        Map<Long, Integer> counts = new LinkedHashMap<>();
        candidates.forEach(id -> counts.put(id, 0));
        for (List<Long> v : votes.values()) {
            if (v.size() != new HashSet<>(v).size() || !allowed.containsAll(v)) throw new IllegalArgumentException("invalid acceptance");
            for (Long id : v) counts.merge(id, 1, Integer::sum);
        }
        List<Long> ranked = candidates.stream().filter(id -> counts.get(id) > 0)
                .sorted(Comparator.<Long>comparingInt(id -> -counts.get(id)).thenComparing(name).thenComparing(key))
                .toList();
        List<Long> unanimous = ranked.stream().filter(id -> counts.get(id) == members).toList();
        List<Long> pool = unanimous.isEmpty() ? ranked : unanimous;
        List<Long> selected = List.copyOf(pool.subList(0, Math.min(2, pool.size())));
        Status status = !unanimous.isEmpty() ? Status.UNANIMOUS : selected.isEmpty() ? Status.FAILED : Status.PARTIAL;
        return new Result(status, selected, members, votes.size(), Collections.unmodifiableMap(counts));
    }
}
