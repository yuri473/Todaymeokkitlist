package com.todaymeokkit.service;

import com.todaymeokkit.config.AppProperties;
import com.todaymeokkit.domain.BattleRoom;
import com.todaymeokkit.domain.Participant;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** 방장 넘겨받기 자격 (명세 §4). */
final class HostRules {
    private HostRules() {}

    /**
     * 방장의 마지막 접속 증거로부터 claim-after 이상 지났을 때,
     * 접속 중인 활성 참여자 중 입장이 가장 빠른 한 명. active는 입장 순서로 정렬되어 있어야 한다.
     */
    static Optional<Participant> eligibleClaimer(BattleRoom room, List<Participant> active, Instant now,
                                                 AppProperties props) {
        Instant hostSeen = active.stream().filter(room::isHost).findFirst()
                .map(Participant::getLastSeenAt).orElse(Instant.EPOCH);
        if (hostSeen.isAfter(now.minusSeconds(props.host().claimAfterSeconds()))) {
            return Optional.empty();
        }
        return active.stream()
                .filter(p -> !room.isHost(p))
                .filter(p -> p.isOnline(now, props.host().onlineWindowSeconds()))
                .findFirst();
    }
}
