package com.todaymeokkit.service;

import com.todaymeokkit.domain.*;
import com.todaymeokkit.repository.*;
import java.time.Instant;
import java.util.*;
import org.springframework.stereotype.Component;

/**
 * 끝난 방의 결과 한 가지 표현 (명세 §11, §11.1). 결과 화면·내 기록·모임 기록·캘린더·CSV가 모두 이것을 쓴다.
 *
 * <p>별도 결과 테이블에 다시 쓰지 않고, 이미 저장된 원천에서 같은 결과를 재현한다(§11.1 "보존 또는 안정적인 재현").
 * 이름·사진은 방을 만들 때 복사한 room_menu 행과, 2차 마감 때 보존한 계열 이름(Payloads.FamilyOutcome)을 쓰므로
 * 이후 카탈로그 이름·사진·활성 여부가 바뀌어도 기록의 의미가 바뀌지 않는다.
 * <ul>
 *   <li>room_decision: 단독 결정 1개 (최초 계열/세부, 결선, 랜덤)</li>
 *   <li>2차 결과의 공동 최고 계열: 최초 공동 종료</li>
 *   <li>추천 수용 단계 결과: 재추천 출력(1–2개)과 수용 인원</li>
 *   <li>나머지 종료 사유: 미결정</li>
 * </ul>
 * 이전 버전 기록(계열 집계가 없는 방)도 같은 모양으로 읽는다.
 */
@Component
public class RoomResults {

    /** 결과 유형 (§11). 화면·기록은 이 값으로 표현을 고른다. */
    public enum Type {
        /** 최초 판정·결선·랜덤으로 1개 결정 */
        SINGLE,
        /** 최초 공동 최고 계열을 남기고 종료 (방식 선택 '마치기', 무투표 포함) */
        TIE_ENDED,
        /** 재추천: 전원이 수용한 메뉴 1개 */
        ALL_ACCEPTED,
        /** 재추천: 전원이 수용한 메뉴 2개 이상 → 앞 2개 */
        JOINT_ACCEPTED,
        /** 재추천: 전원 수용 없음, 양의 표 상위 1–2개 */
        PARTIAL_ACCEPTED,
        /** 결정 없이 종료 (전부 탈락 후 종료, 추천 0표, 빈 제안 종료, 유휴 종료) */
        UNDECIDED
    }

    /**
     * 결과 항목. menuId는 대표 방 메뉴(사진·링크용), family면 name은 계열명이고 menuIds에 유효 세부 메뉴가 모두 있다.
     * accepted는 재추천 수용 인원(그 밖의 유형은 null).
     */
    public record Item(String menuId, String name, String nameEn, String photoName, boolean family,
                       List<String> menuIds, Integer accepted) {}

    /** @param members 고정 참가자 N (마지막으로 마감된 단계 기준) */
    public record Summary(Type type, String method, String closeReason, int members, Instant completedAt,
                          List<Item> items) {
        /** 목록·캘린더용 한 줄 이름. 항목이 없으면 null. */
        public String label(boolean english) {
            if (items.isEmpty()) return null;
            StringJoiner j = new StringJoiner(" · ");
            for (Item i : items) j.add(english && i.nameEn() != null ? i.nameEn() : i.name());
            return j.toString();
        }
    }

    private final RoomPhaseRepository phases;
    private final RoomDecisionRepository decisions;
    private final RoomMenuRepository roomMenus;
    private final ParticipantRepository participants;
    private final Payloads payloads;

    public RoomResults(RoomPhaseRepository phases, RoomDecisionRepository decisions, RoomMenuRepository roomMenus,
                       ParticipantRepository participants, Payloads payloads) {
        this.phases = phases;
        this.decisions = decisions;
        this.roomMenus = roomMenus;
        this.participants = participants;
        this.payloads = payloads;
    }

    /** 끝난 방만. 진행 중이면 빈 값. */
    public Optional<Summary> of(BattleRoom room) {
        if (room.getState() != RoomState.CLOSED) return Optional.empty();
        Map<Long, RoomMenu> byId = new HashMap<>();
        roomMenus.findByRoomIdOrderByPosition(room.getId()).forEach(m -> byId.put(m.getId(), m));
        Optional<Payloads.Outcome> veto = outcome(room, PhaseKind.VETO);
        int members = lastMembers(room);
        Instant at = room.getClosedAt();
        String reason = room.getCloseReason();

        Optional<RoomDecision> decision = decisions.findById(room.getId());
        if (decision.isPresent()) {
            RoomMenu m = byId.get(decision.get().getRoomMenuId());
            Item item = veto.flatMap(o -> o.familyOf(m.getId())).map(f -> familyItem(f, byId))
                    .orElse(menuItem(m, null));
            return Optional.of(new Summary(Type.SINGLE, decision.get().getMethod(), reason, members, at, List.of(item)));
        }
        if (CloseReason.TIE_ENDED.name().equals(reason)) {
            List<Item> items = new ArrayList<>();
            Payloads.Outcome o = veto.orElse(null);
            if (o != null && o.top() != null && o.families() != null) {
                for (Payloads.FamilyOutcome f : o.families()) {
                    if (!o.top().contains(f.key())) continue;
                    items.add(f.menuIds().size() > 1 ? familyItem(f, byId) : menuItem(byId.get(f.representative()), null));
                }
            } else {
                // 이전 버전: 결선 재동점 후보, 없으면 2차 최고점 후보
                Payloads.Outcome legacy = outcome(room, PhaseKind.MAJORITY).filter(x -> !x.next().isEmpty()).orElse(o);
                if (legacy != null) legacy.next().forEach(id -> items.add(menuItem(byId.get(id), null)));
            }
            return Optional.of(new Summary(Type.TIE_ENDED, null, reason, members, at, items));
        }
        if (CloseReason.RECOMMENDED.name().equals(reason)) {
            Optional<Payloads.Outcome> rec = outcome(room, PhaseKind.RECOMMEND);
            if (rec.isPresent() && !rec.get().next().isEmpty()) {
                Payloads.Outcome o = rec.get();
                List<Item> items = new ArrayList<>();
                boolean everyone = true;
                for (Long id : o.next()) {
                    int count = o.counts().getOrDefault(id, 0);
                    everyone &= count == o.members();
                    items.add(menuItem(byId.get(id), count));
                }
                Type type = !everyone ? Type.PARTIAL_ACCEPTED : items.size() == 1 ? Type.ALL_ACCEPTED : Type.JOINT_ACCEPTED;
                return Optional.of(new Summary(type, null, reason, o.members(), at, items));
            }
        }
        return Optional.of(new Summary(Type.UNDECIDED, null, reason, members, at, List.of()));
    }

    private Item familyItem(Payloads.FamilyOutcome f, Map<Long, RoomMenu> byId) {
        RoomMenu rep = byId.get(f.representative());
        return new Item(rep.getId().toString(), f.name(), f.nameEn(), rep.getName(), true,
                f.menuIds().stream().map(String::valueOf).toList(), null);
    }

    private static Item menuItem(RoomMenu m, Integer accepted) {
        return new Item(m.getId().toString(), m.getName(), m.getNameEn(), m.getName(), false,
                List.of(m.getId().toString()), accepted);
    }

    private Optional<Payloads.Outcome> outcome(BattleRoom room, PhaseKind kind) {
        return phases.findFirstByRoomIdAndKindOrderByAttemptDesc(room.getId(), kind)
                .filter(ph -> ph.getOutcome() != null && !ph.getOutcome().contains("\"aborted\""))
                .map(ph -> payloads.read(ph.getOutcome(), Payloads.Outcome.class));
    }

    /** 마지막으로 마감된 단계의 N. 단계가 없으면(빈 방 유휴 종료 등) 현재 활성 자리 수. */
    private int lastMembers(BattleRoom room) {
        int members = -1;
        for (RoomPhase ph : phases.findByRoomIdOrderById(room.getId())) {
            if (ph.getOutcome() == null || ph.getOutcome().contains("\"aborted\"")) continue;
            members = payloads.read(ph.getOutcome(), Payloads.Outcome.class).members();
        }
        return members >= 0 ? members : participants.findActiveByRoomId(room.getId()).size();
    }
}
