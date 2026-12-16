package com.todaymeokkit.account;

import com.todaymeokkit.domain.*;
import com.todaymeokkit.repository.*;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 내 기록 (명세 §3): 진행 중 방 먼저(현재 방장 표시), 완료 방은 제목·날짜·최종 메뉴. */
@Service
public class MyRoomsService {
    public record ActiveRoom(String code, String title, String state, boolean host) {}
    /** finalMenu: 결과 한 줄 이름(복수 결과는 " · "로 연결, 미결정은 null). resultType: RoomResults.Type. */
    public record PastRoom(String code, String title, java.time.Instant closedAt, String finalMenu,
                           String finalMenuEn, String closeReason, String resultType,
                           List<com.todaymeokkit.service.RoomResults.Item> items, Group group) {}
    /** 기록이 연결된 모임. member=false면 이름만 보여 주고 링크하지 않는다 (탈퇴 등). */
    public record Group(String id, String name, boolean member) {}
    public record History(List<ActiveRoom> active, List<PastRoom> past) {}

    private final ParticipantRepository participants;
    private final BattleRoomRepository rooms;
    private final com.todaymeokkit.service.RoomResults results;
    private final MenuGroupRepository groups;
    private final GroupMemberRepository members;
    private final com.todaymeokkit.service.RoomAccess access;

    public MyRoomsService(ParticipantRepository participants, BattleRoomRepository rooms,
                          com.todaymeokkit.service.RoomResults results, MenuGroupRepository groups,
                          GroupMemberRepository members, com.todaymeokkit.service.RoomAccess access) {
        this.participants = participants;
        this.rooms = rooms;
        this.results = results;
        this.groups = groups;
        this.members = members;
        this.access = access;
    }

    /**
     * 내 기록에서 숨기거나 되돌린다 (명세 §11.4). 본인 자리에만 표시하므로 공유 기록·다른 참가자 기록은 그대로다.
     * 끝난 방만 숨길 수 있다.
     */
    @Transactional
    public void setHidden(Long userId, String code, boolean hidden) {
        BattleRoom room = access.find(code);
        Participant seat = participants.findByRoomIdAndUserId(room.getId(), userId).filter(Participant::isActive)
                .orElseThrow(com.todaymeokkit.service.RoomAccess::notFound);
        com.todaymeokkit.service.RoomAccess.requireState(room, RoomState.CLOSED);
        if (hidden) seat.hide(java.time.Instant.now()); else seat.unhide();
    }

    @Transactional(readOnly = true)
    public History history(Long userId) {
        List<ActiveRoom> active = new ArrayList<>();
        List<PastRoom> past = new ArrayList<>();
        List<BattleRoom> mine = new ArrayList<>();
        List<Participant> seats = participants.findActiveByUserId(userId);
        for (Participant p : seats) rooms.findById(p.getRoomId()).ifPresent(mine::add);
        mine.sort(Comparator.comparing(BattleRoom::getLastActivityAt).reversed());

        for (BattleRoom r : mine) {
            Participant seat = seats.stream().filter(p -> p.getRoomId().equals(r.getId())).findFirst().orElseThrow();
            if (r.getState() != RoomState.CLOSED) {
                active.add(new ActiveRoom(r.getCode(), r.getTitle(), r.getState().name(), r.isHost(seat)));
            } else if (!seat.isHidden()) {
                var result = results.of(r).orElseThrow();
                past.add(new PastRoom(r.getCode(), r.getTitle(), r.getClosedAt(),
                        result.label(false), result.label(true), r.getCloseReason(), result.type().name(),
                        result.items(), group(r.getGroupId(), userId)));
            }
        }
        past.sort(Comparator.comparing(PastRoom::closedAt, Comparator.nullsLast(Comparator.reverseOrder())));
        return new History(active, past);
    }

    private Group group(Long groupId, Long userId) {
        if (groupId == null) return null;
        return groups.findById(groupId)
                .map(g -> new Group(g.getId().toString(), g.getName(), members.existsByGroupIdAndUserId(groupId, userId)))
                .orElse(null);
    }
}
