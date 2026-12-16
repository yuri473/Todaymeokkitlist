package com.todaymeokkit.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Component;

/**
 * DB JSON 열(ballot.payload, room_phase.candidates/outcome)의 정규형.
 * 타입과 항목 수는 서비스에서 검사한 뒤에만 저장한다 (명세 §7).
 */
@Component
public class Payloads {
    /** 1차: 제안한 방 메뉴 ID(오름차순, 0–3개). */
    public record Suggest(List<Long> menuIds) {}
    /** 2차: 메뉴별 제외 이유(메뉴 ID 오름차순). */
    public record Veto(List<VetoEntry> vetoes) {}
    public record VetoEntry(Long menuId, String reason) {}
    /** 다수결: 고른 메뉴 하나. */
    public record Majority(Long menuId) {}
    /** 결정 방식 투표: REVOTE / RANDOM / END (명세 §9.3). 최초 실패 후 재추천 투표: RETRY / END (§9.4). */
    public record Method(String method) {}

    /**
     * 이유 응답 (명세 §10.2). 배정된 질문 메뉴별로 고른 reason_id(표시 순서)와,
     * 절대 제외 메뉴에서 켠 추가 체크(strict, 부모 이유의 reason_id). 메뉴 ID 오름차순.
     */
    public record ReasonAnswers(List<ReasonAnswer> answers) {}
    public record ReasonAnswer(Long menuId, List<String> reasons, List<String> strict) {}

    /**
     * 재추천 결과 (명세 §10.4). REASONS 단계 outcome에 함께 저장해 새로고침·재계산 없이 같은 화면을 보인다.
     * status: CANDIDATES / NO_CANDIDATES / MEDICAL_CONFIRMATION_REQUIRED / ERROR(계산 실패).
     * 제목·설명·근거 이름은 계산 시점 문구를 그대로 보존한다 (이후 카탈로그가 바뀌어도 기록은 그대로).
     */
    public record Recommendation(String status, String roomKey, List<RecommendGroup> groups) {}
    public record RecommendGroup(String kind, String tag, String tagName, String tagNameEn, String title,
                                 String explanation, List<RecommendCard> cards) {}
    /** unconfirmed: 강한 회피 특징 중 이 메뉴에서 확인되지 않은 tag_id와 그 이름 (카드에 "확인 필요"로 보인다). */
    public record RecommendCard(Long menuId, List<String> unconfirmed, List<String> unconfirmedNames,
                                List<String> unconfirmedNamesEn) {}

    /** 단계 집계 스냅샷. */
    public record Outcome(int submitted, int members, Map<Long, Integer> counts,
                          Map<Long, Map<String, List<String>>> reasons, List<Long> next,
                          List<FamilyOutcome> families, List<String> top, Map<String, Integer> methods,
                          Recommendation recommendation) {
        public Outcome(int submitted, int members, Map<Long, Integer> counts,
                       Map<Long, Map<String, List<String>>> reasons, List<Long> next) {
            this(submitted, members, counts, reasons, next, null, null, null, null);
        }

        public Outcome(int submitted, int members, Map<Long, Integer> counts,
                       Map<Long, Map<String, List<String>>> reasons, List<Long> next,
                       List<FamilyOutcome> families, List<String> top, Map<String, Integer> methods) {
            this(submitted, members, counts, reasons, next, families, top, methods, null);
        }

        /** 계열로 결정된 메뉴면 그 계열(유효 세부 메뉴가 여럿일 때만). 세부 메뉴 하나면 메뉴 이름을 그대로 쓴다. */
        public Optional<FamilyOutcome> familyOf(Long menuId) {
            if (families == null) return Optional.empty();
            return families.stream().filter(f -> f.menuIds().size() > 1 && f.representative().equals(menuId)).findFirst();
        }
    }

    /**
     * 최초 판정의 계열 집계 (명세 §9.2-6). 이름은 마감 시점 이름을 그대로 보존한다.
     * representative: 계열을 가리키는 방 메뉴(유효 세부 중 최고 S), 결선·룰렛·결정 행에서 계열 대신 쓴다.
     */
    public record FamilyOutcome(String key, String name, String nameEn, Long representative, List<Long> menuIds,
                                int support, int dislike, int net) {}

    private final ObjectMapper mapper;

    public Payloads(ObjectMapper mapper) {
        this.mapper = mapper;
    }

    public String write(Object value) {
        try {
            return mapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    public <T> T read(String json, Class<T> type) {
        try {
            return mapper.readValue(json, type);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("corrupt json column", e);
        }
    }

    public List<Long> readIds(String json) {
        try {
            return mapper.readValue(json, new TypeReference<List<Long>>() {});
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("corrupt json column", e);
        }
    }
}
