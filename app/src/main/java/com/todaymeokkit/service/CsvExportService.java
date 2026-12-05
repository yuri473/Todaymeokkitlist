package com.todaymeokkit.service;

import com.todaymeokkit.domain.*;
import com.todaymeokkit.repository.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 결과 CSV (명세 §9): UTF-8 BOM, CRLF, 방장 전용.
 * 컬럼 menu_name,survives,preference_veto_count,cannot_eat_count,final_choice.
 * 2차 후보 순서대로, 2차 전에 끝났으면 헤더만. 닉네임·개별 기록·이유 설명은 담지 않는다.
 */
@Service
public class CsvExportService {
    static final String HEADER = "menu_name,survives,preference_veto_count,cannot_eat_count,final_choice";

    private final RoomAccess access;
    private final RoomPhaseRepository phases;
    private final RoomMenuRepository roomMenus;
    private final RoomDecisionRepository decisions;
    private final Payloads payloads;

    public CsvExportService(RoomAccess access, RoomPhaseRepository phases, RoomMenuRepository roomMenus,
                            RoomDecisionRepository decisions, Payloads payloads) {
        this.access = access;
        this.phases = phases;
        this.roomMenus = roomMenus;
        this.decisions = decisions;
        this.payloads = payloads;
    }

    @Transactional(readOnly = true)
    public byte[] resultCsv(Actor actor, String code) {
        BattleRoom room = access.find(code);
        access.requireHost(room, actor);
        StringBuilder out = new StringBuilder("﻿").append(HEADER).append("\r\n");

        Optional<RoomPhase> veto = phases.findFirstByRoomIdAndKindOrderByAttemptDesc(room.getId(), PhaseKind.VETO)
                .filter(ph -> ph.getOutcome() != null && !ph.getOutcome().contains("\"aborted\""));
        if (veto.isPresent()) {
            Payloads.Outcome o = payloads.read(veto.get().getOutcome(), Payloads.Outcome.class);
            Set<Long> survivors = new HashSet<>(o.next());
            Long finalId = decisions.findById(room.getId()).map(RoomDecision::getRoomMenuId).orElse(null);
            Map<Long, RoomMenu> byId = new HashMap<>();
            roomMenus.findByRoomIdOrderByPosition(room.getId()).forEach(m -> byId.put(m.getId(), m));
            for (Long id : payloads.readIds(veto.get().getCandidates())) {
                Map<String, List<String>> r = o.reasons().getOrDefault(id, Map.of());
                out.append(CsvSupport.cell(byId.get(id).getName(), true)).append(',')
                        .append(survivors.contains(id)).append(',')
                        .append(r.getOrDefault(VetoReason.PREFERENCE.name(), List.of()).size()).append(',')
                        .append(r.getOrDefault(VetoReason.CANNOT_EAT.name(), List.of()).size()).append(',')
                        .append(id.equals(finalId)).append("\r\n");
            }
        }
        return out.toString().getBytes(StandardCharsets.UTF_8);
    }

    public static String filename(BattleRoom room) {
        return "menu-result-" + room.getCode() + ".csv";
    }
}
