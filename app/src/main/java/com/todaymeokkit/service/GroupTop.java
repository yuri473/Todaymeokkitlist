package com.todaymeokkit.service;

import com.todaymeokkit.catalog.CatalogQuery;
import com.todaymeokkit.domain.*;
import com.todaymeokkit.repository.*;
import java.util.*;
import org.springframework.stereotype.Component;

/**
 * 모임 방의 직전 상위 최대 3개 (명세 §8). 모임의 가장 최근 완료 방 하나만 본다(오래된 방으로 소급하지 않는다).
 * <ul>
 *   <li>최초 판정으로 끝난 방(정상·결선·랜덤·공동 종료·최초 실패 종료): 최초 순점수 S = 제안 − 일반 불호.
 *       절대 제외된 메뉴는 빼고, 음수 등 후순위는 3개를 채우는 데 쓴다.</li>
 *   <li>재추천 수용 집계가 있는 방: 실제 수용 인원만(최초 점수와 섞지 않는다). 전부 0표면 생략,
 *       일부 양의 표가 있으면 0표 후순위로 3개까지 채운다.</li>
 *   <li>재추천 계산만 하고 수용 집계가 없는 방, 집계가 없는 방, 첫 이용: 생략.</li>
 * </ul>
 * 점수 내림차순, 동률은 이름(가나다) 순. 같은 계열은 최고 순위 세부 메뉴 하나만 남기고 다른 계열로 채운다.
 */
@Component
public class GroupTop {

    /** 순위 후보 하나. family가 null이면 그 메뉴 혼자 한 계열이다. */
    public record Entry(Long menuId, String name, String family, int score, boolean excluded) {}

    /** 순위만 계산 (부족하면 있는 만큼). */
    public static List<Long> rank(List<Entry> entries, boolean acceptance) {
        if (acceptance && entries.stream().noneMatch(e -> e.score() > 0)) return List.of();
        List<Entry> sorted = entries.stream().filter(e -> !e.excluded())
                .sorted(Comparator.comparingInt((Entry e) -> -e.score()).thenComparing(Entry::name).thenComparing(Entry::menuId))
                .toList();
        Set<String> families = new HashSet<>();
        List<Long> out = new ArrayList<>();
        for (Entry e : sorted) {
            String family = e.family() != null ? e.family() : CatalogQuery.CUSTOM_FAMILY_PREFIX + "#" + e.menuId();
            if (!families.add(family)) continue;
            out.add(e.menuId());
            if (out.size() == 3) break;
        }
        return out;
    }

    private final BattleRoomRepository rooms;
    private final RoomPhaseRepository phases;
    private final RoomMenuRepository roomMenus;
    private final Payloads payloads;

    public GroupTop(BattleRoomRepository rooms, RoomPhaseRepository phases, RoomMenuRepository roomMenus, Payloads payloads) {
        this.rooms = rooms;
        this.phases = phases;
        this.roomMenus = roomMenus;
        this.payloads = payloads;
    }

    /** 모임 직전 완료 방의 상위 메뉴 행 (그 방의 room_menu 스냅샷). 없으면 빈 목록. */
    public List<RoomMenu> top(Long groupId) {
        List<BattleRoom> closed = rooms.findClosedByGroup(groupId, RoomState.CLOSED);
        if (closed.isEmpty()) return List.of();
        BattleRoom last = closed.get(0);
        Map<Long, RoomMenu> byId = new HashMap<>();
        roomMenus.findByRoomIdOrderByPosition(last.getId()).forEach(m -> byId.put(m.getId(), m));

        Optional<RoomPhase> recommend = closed(last, PhaseKind.RECOMMEND);
        if (recommend.isPresent()) {
            Payloads.Outcome o = payloads.read(recommend.get().getOutcome(), Payloads.Outcome.class);
            List<Entry> entries = new ArrayList<>();
            for (Long id : payloads.readIds(recommend.get().getCandidates())) {
                RoomMenu m = byId.get(id);
                entries.add(new Entry(id, m.getName(), m.getFamilyKey(), o.counts().getOrDefault(id, 0), false));
            }
            return rank(entries, true).stream().map(byId::get).toList();
        }
        if (closed(last, PhaseKind.REASONS).isPresent()) return List.of();   // 재추천 집계 없음
        Optional<RoomPhase> veto = closed(last, PhaseKind.VETO);
        if (veto.isEmpty()) return List.of();
        Payloads.Outcome o = payloads.read(veto.get().getOutcome(), Payloads.Outcome.class);
        List<Entry> entries = new ArrayList<>();
        for (Long id : payloads.readIds(veto.get().getCandidates())) {
            RoomMenu m = byId.get(id);
            boolean excluded = !o.reasons().getOrDefault(id, Map.of()).getOrDefault(VetoReason.CANNOT_EAT.name(), List.of()).isEmpty();
            entries.add(new Entry(id, m.getName(), m.getFamilyKey(), o.counts().getOrDefault(id, 0), excluded));
        }
        return rank(entries, false).stream().map(byId::get).toList();
    }

    private Optional<RoomPhase> closed(BattleRoom room, PhaseKind kind) {
        return phases.findFirstByRoomIdAndKindOrderByAttemptDesc(room.getId(), kind)
                .filter(ph -> ph.getOutcome() != null && !ph.getOutcome().contains("\"aborted\""));
    }
}
