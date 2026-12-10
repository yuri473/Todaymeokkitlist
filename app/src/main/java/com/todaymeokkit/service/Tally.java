package com.todaymeokkit.service;

import com.todaymeokkit.domain.Ballot;
import com.todaymeokkit.domain.Participant;
import java.util.*;

/**
 * 진행 중 집계 규칙: 활성 자리당 가장 최근 표 한 건만 센다 (명세 §3, §7).
 * 계정 가져오기로 합쳐진 자리의 표는 대표 자리의 표로 보고, 확정 시각이 더 최근인 것(같으면 ID가 큰 것)을 쓴다.
 */
public final class Tally {
    private Tally() {}

    /** 대표 자리 ID → 유효한 표. 활성 대표 자리만 포함. */
    public static Map<Long, Ballot> effective(List<Ballot> ballots, Collection<Participant> allSeats,
                                              Set<Long> activeIds) {
        Map<Long, Participant> byId = new HashMap<>();
        for (Participant p : allSeats) byId.put(p.getId(), p);
        Map<Long, Ballot> result = new LinkedHashMap<>();
        for (Ballot b : ballots) {
            Participant seat = byId.get(b.getParticipantId());
            Long rep = seat == null ? b.getParticipantId() : seat.representativeId();
            if (!activeIds.contains(rep)) continue;
            Ballot current = result.get(rep);
            if (current == null || newer(b, current)) result.put(rep, b);
        }
        return result;
    }

    public record PreferenceOutcome(Map<Long, Integer> scores, List<Long> winners) {}

    /** 절대 제외 우선, 제안 +1, 일반 불호 -1. 최고점 0도 유효하다. */
    public static PreferenceOutcome preferences(List<Long> candidates, Map<Long, Integer> suggestions,
            Map<Long, Map<String, List<String>>> reasons) {
        Map<Long, Integer> scores = new HashMap<>(suggestions);
        List<Long> winners = new ArrayList<>();
        int top = 0;
        for (Long id : candidates) {
            Map<String, List<String>> opinions = reasons.getOrDefault(id, Map.of());
            if (opinions.containsKey("CANNOT_EAT")) continue;
            int score = scores.getOrDefault(id, 0) - opinions.getOrDefault("PREFERENCE", List.of()).size();
            scores.put(id, score);
            if (score < top) continue;
            if (score > top) {
                winners.clear();
                top = score;
            }
            winners.add(id);
        }
        return new PreferenceOutcome(scores, winners);
    }

    private static boolean newer(Ballot a, Ballot b) {
        int c = a.getSubmittedAt().compareTo(b.getSubmittedAt());
        return c > 0 || (c == 0 && a.getId() > b.getId());
    }
}
