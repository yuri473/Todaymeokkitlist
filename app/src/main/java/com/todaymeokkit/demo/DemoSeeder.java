package com.todaymeokkit.demo;

import com.todaymeokkit.account.AccountService;
import com.todaymeokkit.account.GroupService;
import com.todaymeokkit.domain.Actor;
import com.todaymeokkit.domain.AppUser;
import com.todaymeokkit.repository.AppUserRepository;
import com.todaymeokkit.service.BallotInput;
import com.todaymeokkit.service.RoomService;
import com.todaymeokkit.service.RoomView;
import com.todaymeokkit.service.VotingService;
import java.util.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * 시연용 합성 데모 데이터 (명세 §12: Flyway 초기화·데모 시드는 덤프 복원과 별도 경로).
 * {@code --app.demo-seed=true}로 실행할 때 한 번만 만든다(데모 계정이 있으면 건너뜀).
 * 실제 서비스 로직(가입·목록·방·투표)을 그대로 거쳐 만들므로 규칙에 맞는 데이터만 생긴다.
 *
 * <ul>
 *   <li>계정 demo1(민지, 목록 소유자) · demo2(준호) · demo3(수아), 비밀번호 {@value #PASSWORD}</li>
 *   <li>메뉴 목록 '동아리용' (세 명 모두 멤버)</li>
 *   <li>그 목록으로 끝낸 방 5개: 날짜별 최종 메뉴, 1·2차 결과, 빠진 메뉴 이유, 교체 추천(마라샹궈)을 보여 준다</li>
 * </ul>
 */
@Component
@ConditionalOnProperty(name = "app.demo-seed", havingValue = "true")
public class DemoSeeder implements ApplicationRunner {
    public static final String PASSWORD = "demo-pass-2026";
    private static final Logger log = LoggerFactory.getLogger(DemoSeeder.class);

    private final AccountService accounts;
    private final AppUserRepository users;
    private final GroupService groups;
    private final RoomService rooms;
    private final VotingService voting;

    public DemoSeeder(AccountService accounts, AppUserRepository users, GroupService groups, RoomService rooms,
                      VotingService voting) {
        this.accounts = accounts;
        this.users = users;
        this.groups = groups;
        this.rooms = rooms;
        this.voting = voting;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (users.existsByUsername("demo1")) {
            log.info("demo seed: 이미 있음, 건너뜀");
            return;
        }
        AppUser minji = accounts.signup("demo1", "민지", PASSWORD, PASSWORD);
        AppUser junho = accounts.signup("demo2", "준호", PASSWORD, PASSWORD);
        AppUser sua = accounts.signup("demo3", "수아", PASSWORD, PASSWORD);
        Actor a = Actor.user(minji.getId()), b = Actor.user(junho.getId()), c = Actor.user(sua.getId());

        String groupId = groups.create(minji.getId(), "동아리용").id();
        String token = groups.rotateInvite(minji.getId(), groupId).token();
        groups.accept(junho.getId(), token);
        groups.accept(sua.getId(), token);
        groups.rotateInvite(minji.getId(), groupId); // 덤프에 쓸 수 있는 초대 토큰을 남기지 않는다

        // 방 1~2: 마라샹궈(직접 추가)가 1차 후보에 올라 교체 추천이 생긴다
        room(a, b, c, groupId, "동아리 회식", List.of("피자", "+마라샹궈:CHINESE"), List.of("치킨"), List.of(),
                Map.of(), List.of("피자", "피자", "치킨"));
        room(a, b, c, groupId, "시험 끝난 날", List.of("+마라샹궈:CHINESE", "떡볶이"), List.of("김밥"), List.of("떡볶이"),
                Map.of("김밥", "PREFERENCE"), List.of());
        // 방 3: 다수결
        room(a, b, c, groupId, "금요일 저녁", List.of("치킨", "피자"), List.of("치킨"), List.of("김치찌개"),
                Map.of("김치찌개", "PREFERENCE"), List.of("치킨", "치킨", "피자"));
        // 방 4~5: 2차에서 하나만 남음
        room(a, b, c, groupId, "점심 회의", List.of("김치찌개"), List.of("비빔밥"), List.of("초밥"),
                Map.of("비빔밥", "PREFERENCE", "초밥", "CANNOT_EAT"), List.of());
        room(a, b, c, groupId, "MT 마지막 날", List.of("돈가스", "라멘"), List.of(), List.of("짜장면"),
                Map.of("짜장면", "PREFERENCE"), List.of());
        log.info("demo seed: 계정 3, 목록 1, 방 5 생성");
    }

    /**
     * 세 명이 목록으로 방을 진행한다. suggest*: 메뉴 이름(직접 추가는 "+이름:분류"), vetoes: 메뉴 이름 → 이유(민지가 냄),
     * majority: 생존이 둘 이상일 때 세 명의 다수결 표(비어 있으면 2차에서 끝나야 함).
     */
    private void room(Actor a, Actor b, Actor c, String groupId, String title, List<String> suggestA, List<String> suggestB,
                      List<String> suggestC, Map<String, String> vetoes, List<String> majority) {
        RoomView v = rooms.create(a, "민지", "%s님의 메뉴 고르기", groupId);
        String code = v.code();
        rooms.updateSettings(a, code, title, null);
        rooms.join(b, code, "준호");
        rooms.join(c, code, "수아");
        v = rooms.start(a, code, null);
        voting.submit(a, code, v.phaseId(), suggest(v, suggestA));
        voting.submit(b, code, v.phaseId(), suggest(v, suggestB));
        v = voting.submit(c, code, v.phaseId(), suggest(v, suggestC)).room();

        Map<String, String> ids = names(v);
        List<BallotInput.VetoChoice> mine = new ArrayList<>();
        vetoes.forEach((name, reason) -> mine.add(new BallotInput.VetoChoice(ids.get(name), reason)));
        voting.submit(a, code, v.phaseId(), new BallotInput(null, mine, null));
        voting.submit(b, code, v.phaseId(), new BallotInput(null, List.of(), null));
        v = voting.submit(c, code, v.phaseId(), new BallotInput(null, List.of(), null)).room();
        if ("CLOSED".equals(v.state())) return;
        if ("FAILED".equals(v.state())) {         // 재추천 여부도 전원 투표 (명세 §9.4)
            for (Actor p : new Actor[] {a, b, c}) v = voting.submit(p, code, v.phaseId(), new BallotInput(null, null, null, null, null, "END")).room();
            return;
        }
        // 공동 최고 계열: 세 명 모두 방식 투표 (명세 §9.3). 결선 표가 없으면 공동 종료.
        Actor[] people = {a, b, c};
        String method = majority.isEmpty() ? "END" : "REVOTE";
        for (Actor p : people) {
            v = voting.submit(p, code, v.phaseId(), new BallotInput(null, null, null, null, null, method)).room();
        }
        if (!"MAJORITY".equals(v.state())) return;
        Map<String, String> after = names(v);
        for (int i = 0; i < people.length; i++) {
            v = voting.submit(people[i], code, v.phaseId(), new BallotInput(null, null, v.candidateIds().contains(after.get(majority.get(i))) ? after.get(majority.get(i)) : v.candidateIds().get(0))).room();
        }
    }

    private static BallotInput suggest(RoomView v, List<String> picks) {
        Map<String, String> ids = names(v);
        List<BallotInput.MenuChoice> out = new ArrayList<>();
        for (String p : picks) {
            if (p.startsWith("+")) {
                String[] parts = p.substring(1).split(":");
                out.add(new BallotInput.MenuChoice(null, parts[0], parts[1]));
            } else {
                out.add(new BallotInput.MenuChoice(ids.get(p), null, null));
            }
        }
        return new BallotInput(out, null, null);
    }

    private static Map<String, String> names(RoomView v) {
        Map<String, String> m = new HashMap<>();
        v.menus().forEach(x -> m.put(x.name(), x.id()));
        return m;
    }
}
