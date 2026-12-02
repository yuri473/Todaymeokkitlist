package com.todaymeokkit.service;

import com.todaymeokkit.domain.GamePlayer;
import com.todaymeokkit.domain.Participant;
import java.time.Instant;
import java.util.*;

/**
 * 대표 자리별 게임 슬롯 (명세 §3 가져오기 규칙 포함).
 * 응원·준비는 같은 자리로 중복 집계하지 않는다. 응원은 최초 선택이 확정.
 * 기록이 충돌하면 완료 기록 우선, 둘 다 있으면 최신 기록 하나만.
 */
public final class GameSlots {
    private GameSlots() {}

    public record Slot(Long rep, GamePlayer support, boolean ready, boolean counted, GamePlayer record) {
        public Long menuId() { return support.getRoomMenuId(); }
        public boolean hasRecord() { return record != null; }
    }

    /** 활성 대표 자리 → 슬롯. 응원 순서(최초 선택 시각) 유지. */
    public static Map<Long, Slot> compute(List<GamePlayer> rows, Collection<Participant> seats, Set<Long> activeIds) {
        Map<Long, Participant> byId = new HashMap<>();
        seats.forEach(p -> byId.put(p.getId(), p));
        Map<Long, List<GamePlayer>> groups = new LinkedHashMap<>();
        for (GamePlayer g : rows) { // selectedAt 오름차순
            Participant seat = byId.get(g.getParticipantId());
            Long rep = seat == null ? g.getParticipantId() : seat.representativeId();
            if (!activeIds.contains(rep)) continue;
            groups.computeIfAbsent(rep, k -> new ArrayList<>()).add(g);
        }
        Map<Long, Slot> out = new LinkedHashMap<>();
        groups.forEach((rep, list) -> {
            GamePlayer first = list.get(0);
            boolean ready = list.stream().anyMatch(g -> g.getReadyAt() != null);
            boolean counted = list.stream().anyMatch(GamePlayer::isCountedSlot);
            GamePlayer record = list.stream().filter(g -> g.getElapsedMs() != null)
                    .max(Comparator.comparing(GamePlayer::getRecordedAt)).orElse(null);
            out.put(rep, new Slot(rep, first, ready, counted, record));
        });
        return out;
    }

    public static Instant earliest(GamePlayer a, GamePlayer b) {
        return a.getSelectedAt().isBefore(b.getSelectedAt()) ? a.getSelectedAt() : b.getSelectedAt();
    }
}
