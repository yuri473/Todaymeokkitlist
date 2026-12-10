package com.todaymeokkit.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Map;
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

    public record Reasons(List<String> positive, List<String> negative) {}

    /** 단계 집계 스냅샷. */
    public record Outcome(int submitted, int members, Map<Long, Integer> counts,
                          Map<Long, Map<String, List<String>>> reasons, List<Long> next) {}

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
