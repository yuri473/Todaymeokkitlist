package com.todaymeokkit.service;

import com.todaymeokkit.api.ApiException;
import com.todaymeokkit.config.AppProperties;
import com.todaymeokkit.domain.*;
import com.todaymeokkit.repository.*;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 방 생성·입장·방장 넘겨받기·대기실 설정·시작 (명세 §3, §4).
 * 모든 변경은 방 행을 SELECT FOR UPDATE로 잠근 뒤 같은 트랜잭션에서 검증하고 반영한다.
 */
@Service
public class RoomService {
    private final BattleRoomRepository rooms;
    private final ParticipantRepository participants;
    private final MenuRepository menus;
    private final RoomMenuRepository roomMenus;
    private final RoomPhaseRepository phases;
    private final GuestService guestService;
    private final RoomAccess access;
    private final RoomViewAssembler views;
    private final Payloads payloads;
    private final Clock clock;
    private final AppProperties props;

    public RoomService(BattleRoomRepository rooms, ParticipantRepository participants, MenuRepository menus,
                       RoomMenuRepository roomMenus, RoomPhaseRepository phases, GuestService guestService,
                       RoomAccess access, RoomViewAssembler views, Payloads payloads, Clock clock,
                       AppProperties props) {
        this.rooms = rooms;
        this.participants = participants;
        this.menus = menus;
        this.roomMenus = roomMenus;
        this.phases = phases;
        this.guestService = guestService;
        this.access = access;
        this.views = views;
        this.payloads = payloads;
        this.clock = clock;
        this.props = props;
    }

    // ---------------------------------------------------------------- 생성·입장

    /** 새 방을 만들고 만든 사람을 방장으로 등록한다. 삽입 순서: 방 → 참여자 → 방장 FK. */
    @Transactional
    public RoomView create(Actor actor, String rawNickname, String defaultTitlePattern) {
        requireActor(actor);
        String nickname = nickname(rawNickname);
        String title = TextRules.clean(String.format(defaultTitlePattern, nickname), TextRules.TITLE_MIN, TextRules.TITLE_MAX);
        if (title == null) title = nickname + " room";
        Instant now = now();

        BattleRoom room = saveWithUniqueCode(title, now);
        Participant host = participants.save(Participant.forActor(room.getId(), actor, nickname, now));
        room.assignHost(host.getId());

        int position = 1;
        for (Menu menu : menus.findByDefaultPositionNotNullOrderByDefaultPosition()) {
            roomMenus.save(RoomMenu.fromCatalog(room.getId(), menu, MenuOrigin.DEFAULT, position++));
        }
        guestService.touch(actor.guestId());
        participants.flush();
        return views.build(room, host, now);
    }

    public record JoinResult(RoomView room, boolean created) {}

    /**
     * 닉네임으로 입장. 이미 참여 중이면 기존 자리를 돌려준다(재접속).
     * 신규 입장은 대기실에서만, 최대 인원까지 허용한다.
     */
    @Transactional
    public JoinResult join(Actor actor, String code, String rawNickname) {
        requireActor(actor);
        BattleRoom room = access.lock(code);
        Instant now = now();

        Optional<Participant> existing = access.seat(room, actor);
        if (existing.isPresent()) {
            Participant p = existing.get();
            p.seen(now);
            return new JoinResult(views.build(room, p, now), false);
        }

        if (room.getState() == RoomState.CLOSED) {
            throw new ApiException(HttpStatus.CONFLICT, "ROOM_CLOSED", "이미 끝난 방이에요.");
        }
        if (room.getState() != RoomState.LOBBY) {
            throw new ApiException(HttpStatus.CONFLICT, "ROOM_ALREADY_STARTED", "이미 시작된 방이라 새로 들어갈 수 없어요.");
        }
        String nickname = nickname(rawNickname);
        if (participants.findActiveByRoomId(room.getId()).size() >= props.room().maxMembers()) {
            throw new ApiException(HttpStatus.CONFLICT, "ROOM_FULL",
                    "방이 가득 찼어요. (최대 " + props.room().maxMembers() + "명)");
        }
        Participant p = participants.save(Participant.forActor(room.getId(), actor, nickname, now));
        room.touchActivity(now);
        room.changeVersion();
        guestService.touch(actor.guestId());
        participants.flush();
        return new JoinResult(views.build(room, p, now), true);
    }

    // ---------------------------------------------------------------- 조회

    @Transactional(readOnly = true)
    public RoomView get(Actor actor, String code) {
        BattleRoom room = access.find(code);
        Participant me = access.requireSeat(room, actor);
        return views.build(room, me, now());
    }

    /** 초대 링크 화면용. 참여 여부와 무관하게 공개해도 되는 정보만. */
    @Transactional(readOnly = true)
    public RoomSummary summary(Actor actor, String code) {
        BattleRoom room = access.find(code);
        boolean host = access.seat(room, actor).map(room::isHost).orElse(false);
        return new RoomSummary(room.getCode(), room.getTitle(), room.getState().name(),
                participants.findActiveByRoomId(room.getId()).size(), host);
    }

    @Transactional(readOnly = true)
    public boolean isParticipant(Actor actor, String code) {
        if (actor == null || actor.isAnonymous() || !RoomCode.isValid(code)) return false;
        return rooms.findByCode(code).flatMap(r -> access.seat(r, actor)).isPresent();
    }

    /** 현재 신원의 진행 중인 방 목록(홈 '이어서 하기'). */
    @Transactional(readOnly = true)
    public List<RoomSummary> activeRooms(Actor actor) {
        if (actor == null || actor.isAnonymous()) return List.of();
        List<RoomSummary> result = new ArrayList<>();
        for (Participant p : participants.findOpenSeats(actor.userId(), actor.guestId(), RoomState.CLOSED)) {
            rooms.findById(p.getRoomId()).ifPresent(r -> result.add(new RoomSummary(
                    r.getCode(), r.getTitle(), r.getState().name(),
                    participants.findActiveByRoomId(r.getId()).size(), r.isHost(p))));
        }
        return result;
    }

    // ---------------------------------------------------------------- 접속·방장

    /** 화면이 열린 동안 보내는 접속 신호. 방 활동 시각(만료)은 연장하지 않는다. */
    @Transactional
    public void heartbeat(Actor actor, String code) {
        BattleRoom room = access.find(code);
        access.requireSeat(room, actor).seen(now());
    }

    /**
     * 방장 넘겨받기 (명세 §4).
     * 방장의 마지막 접속 증거로부터 claim-after 이상 지났고,
     * 요청자가 접속 중인 활성 참여자 중 입장이 가장 빠를 때만 승인한다.
     */
    @Transactional
    public RoomView claimHost(Actor actor, String code) {
        BattleRoom room = access.lock(code);
        Participant me = access.requireSeat(room, actor);
        Instant now = now();
        me.seen(now); // 버튼을 누른 것 자체가 접속 증거

        if (room.getState() == RoomState.CLOSED) {
            throw new ApiException(HttpStatus.CONFLICT, "ROOM_CLOSED", "이미 끝난 방이에요.");
        }
        if (room.isHost(me)) {
            return views.build(room, me, now); // 이미 방장: 현재 상태 반환
        }
        participants.flush();
        List<Participant> active = participants.findActiveByRoomId(room.getId());
        if (!HostRules.eligibleClaimer(room, active, now, props).map(p -> p.getId().equals(me.getId())).orElse(false)) {
            throw new ApiException(HttpStatus.CONFLICT, "HOST_CLAIM_NOT_ALLOWED", "지금은 방장을 넘겨받을 수 없어요.");
        }
        room.assignHost(me.getId());
        room.touchActivity(now);
        guestService.touch(actor.guestId());
        return views.build(room, me, now);
    }

    // ---------------------------------------------------------------- 방장 액션

    @Transactional
    public RoomView updateSettings(Actor actor, String code, String rawTitle, Integer stateVersion) {
        BattleRoom room = access.lock(code);
        Participant me = access.requireHost(room, actor);
        if (room.getState() != RoomState.LOBBY) {
            throw new ApiException(HttpStatus.CONFLICT, "ROOM_ALREADY_STARTED", "대기실에서만 바꿀 수 있어요.");
        }
        RoomAccess.checkVersion(room, stateVersion);
        String title = TextRules.clean(rawTitle, TextRules.TITLE_MIN, TextRules.TITLE_MAX);
        if (title == null) throw RoomAccess.invalid("title", "방 제목은 2–40자로 입력해 주세요.");
        Instant now = now();
        room.rename(title);
        room.touchActivity(now);
        guestService.touch(actor.guestId());
        return views.build(room, me, now);
    }

    /** 1차 시작: 멤버와 후보를 고정하고 SUGGEST 단계를 연다. */
    @Transactional
    public RoomView start(Actor actor, String code, Integer stateVersion) {
        BattleRoom room = access.lock(code);
        Participant me = access.requireHost(room, actor);
        if (room.getState() != RoomState.LOBBY) {
            throw new ApiException(HttpStatus.CONFLICT, "ROOM_ALREADY_STARTED", "이미 시작된 방이에요.");
        }
        RoomAccess.checkVersion(room, stateVersion);
        int count = participants.findActiveByRoomId(room.getId()).size();
        if (count < props.room().minMembers()) {
            throw new ApiException(HttpStatus.CONFLICT, "NOT_ENOUGH_MEMBERS",
                    props.room().minMembers() + "명 이상 모여야 시작할 수 있어요.");
        }
        Instant now = now();
        List<Long> candidates = roomMenus.findByRoomIdOrderByPosition(room.getId()).stream().map(RoomMenu::getId).toList();
        phases.save(new RoomPhase(room.getId(), PhaseKind.SUGGEST, 1, payloads.write(candidates), now));
        room.changeState(RoomState.SUGGEST);
        room.touchActivity(now);
        guestService.touch(actor.guestId());
        phases.flush();
        return views.build(room, me, now);
    }

    // ---------------------------------------------------------------- 내부

    private BattleRoom saveWithUniqueCode(String title, Instant now) {
        for (int attempt = 0; attempt < 5; attempt++) {
            String code = RoomCode.generate();
            if (rooms.findByCode(code).isPresent()) continue;
            try {
                return rooms.saveAndFlush(new BattleRoom(code, title, now));
            } catch (DataIntegrityViolationException e) {
                // 극히 드문 코드 충돌: 다시 생성
            }
        }
        throw new IllegalStateException("could not allocate room code");
    }

    private static void requireActor(Actor actor) {
        if (actor == null || actor.isAnonymous()) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "IDENTITY_REQUIRED", "신원을 확인할 수 없어요.");
        }
    }

    private static String nickname(String raw) {
        String n = TextRules.clean(raw, TextRules.NICKNAME_MIN, TextRules.NICKNAME_MAX);
        if (n == null) throw RoomAccess.invalid("nickname", "닉네임은 2–20자로 입력해 주세요.");
        return n;
    }

    private Instant now() {
        return Instant.now(clock);
    }
}
