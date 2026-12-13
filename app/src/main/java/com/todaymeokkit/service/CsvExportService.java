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
    private final RoomResults results;
    private final Payloads payloads;

    public CsvExportService(RoomAccess access, RoomPhaseRepository phases, RoomMenuRepository roomMenus,
                            RoomResults results, Payloads payloads) {
        this.access = access;
        this.phases = phases;
        this.roomMenus = roomMenus;
        this.results = results;
        this.payloads = payloads;
    }

    /**
     * 실제로 결정·수용된 방 메뉴 ID (RoomResults와 같은 원천). 계열로 결정되면 유효 세부 메뉴 모두,
     * 재추천이면 출력된 1–2개. 공동 종료·미결정은 비어 있다.
     */
    private Set<Long> finalIds(BattleRoom room) {
        Set<Long> ids = new HashSet<>();
        results.of(room).filter(s -> s.type() != RoomResults.Type.TIE_ENDED && s.type() != RoomResults.Type.UNDECIDED)
                .ifPresent(s -> s.items().forEach(i -> i.menuIds().forEach(id -> ids.add(Long.valueOf(id)))));
        return ids;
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
            Set<Long> finals = finalIds(room);
            Map<Long, RoomMenu> byId = new HashMap<>();
            roomMenus.findByRoomIdOrderByPosition(room.getId()).forEach(m -> byId.put(m.getId(), m));
            for (Long id : payloads.readIds(veto.get().getCandidates())) {
                Map<String, List<String>> r = o.reasons().getOrDefault(id, Map.of());
                out.append(CsvSupport.cell(byId.get(id).getName(), true)).append(',')
                        .append(survivors.contains(id)).append(',')
                        .append(r.getOrDefault(VetoReason.PREFERENCE.name(), List.of()).size()).append(',')
                        .append(r.getOrDefault(VetoReason.CANNOT_EAT.name(), List.of()).size()).append(',')
                        .append(finals.contains(id)).append("\r\n");
            }
        }
        return out.toString().getBytes(StandardCharsets.UTF_8);
    }

    /** 회원 자신의 종료 기록만, 개인별 표 없이 현재 언어에 맞춰 출력한다. */
    @Transactional(readOnly = true)
    public byte[] historyCsv(Actor actor, String code, Locale locale) {
        BattleRoom room = access.find(code);
        Participant seat = access.requireSeat(room, actor);
        RoomAccess.requireState(room, RoomState.CLOSED);
        if (actor.userId() == null) throw new com.todaymeokkit.api.ApiException(
                org.springframework.http.HttpStatus.UNAUTHORIZED, "LOGIN_REQUIRED", "로그인이 필요해요.");
        if (seat.isHidden()) throw RoomAccess.notFound();   // 개인 숨김은 개인 CSV에도 반영 (명세 §11.4)
        boolean english = "en".equals(locale.getLanguage());
        StringBuilder out = new StringBuilder("﻿");
        out.append(english ? "menu,stage,selected_count,status" : "메뉴,단계,의견인원,상태").append("\r\n");
        Set<Long> finals = finalIds(room);
        RoomResults.Type type = results.of(room).map(RoomResults.Summary::type).orElse(RoomResults.Type.UNDECIDED);
        // 부분 수용은 확정·전원 합의로 표현하지 않는다 (명세 U11)
        String finalStatus = switch (type) {
            case ALL_ACCEPTED, JOINT_ACCEPTED -> english ? "Accepted by all" : "전원 수용";
            case PARTIAL_ACCEPTED -> english ? "Partly accepted" : "부분 수용";
            default -> english ? "Decided" : "확정";
        };
        for (PhaseKind kind : List.of(PhaseKind.SUGGEST, PhaseKind.MAJORITY, PhaseKind.RECOMMEND)) {
            var phase = phases.findFirstByRoomIdAndKindOrderByAttemptDesc(room.getId(), kind);
            if (phase.isEmpty() || phase.get().getOutcome() == null || phase.get().getOutcome().contains("\"aborted\"")) continue;
            var outcome = payloads.read(phase.get().getOutcome(), Payloads.Outcome.class);
            String stage = switch (kind) {
                case SUGGEST -> english ? "Suggestion" : "제안";
                case MAJORITY -> english ? "Runoff" : "결선";
                case RECOMMEND -> english ? "Recommendation" : "추천";
                default -> kind.name();
            };
            for (Long id : kind == PhaseKind.SUGGEST ? outcome.next() : payloads.readIds(phase.get().getCandidates())) {
                int count = outcome.counts().getOrDefault(id, 0);
                if (count == 0) continue;
                RoomMenu menu = roomMenus.findById(id).orElseThrow();
                String name = english && menu.getNameEn() != null ? menu.getNameEn() : menu.getName();
                String status = english ? "Recorded" : "기록";
                if (finals.contains(id)) status = finalStatus;
                else if (kind == PhaseKind.RECOMMEND && outcome.next().contains(id))
                    status = english ? "Recommended" : "추천";
                out.append(CsvSupport.cell(name, true)).append(',').append(stage).append(',')
                        .append(count).append(',').append(status).append("\r\n");
            }
        }
        return out.toString().getBytes(StandardCharsets.UTF_8);
    }

    public static String filename(BattleRoom room) {
        return "menu-result-" + room.getCode() + ".csv";
    }
}
