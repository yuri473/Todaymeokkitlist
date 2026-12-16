package com.todaymeokkit.service;

import com.todaymeokkit.catalog.CatalogQuery;
import com.todaymeokkit.catalog.CatalogSnapshot;
import com.todaymeokkit.domain.BattleRoom;
import com.todaymeokkit.domain.Menu;
import com.todaymeokkit.domain.MenuOrigin;
import com.todaymeokkit.domain.RoomMenu;
import com.todaymeokkit.repository.MenuRepository;
import com.todaymeokkit.repository.RoomMenuRepository;
import java.util.*;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

/**
 * 방을 만들 때 기본 그리드를 한 번 정해 room_menu에 저장한다 (명세 §6.4 4번: 새로고침·재접속에도 다시 뽑지 않는다).
 * 카드와 펼치기 후보 모두 투표가 참조할 수 있는 room_menu 행이다. 이름·영문명·분류는 그 시점 카탈로그 값의 스냅샷.
 *
 * app.catalog.source=none(CatalogQuery 빈 없음)일 때만 기존 대표 메뉴 20개를 쓴다. db 구현이 기본값이 되면 지운다.
 */
@Component
public class RoomGridService {
    private final CatalogQuery catalog;
    private final MenuRepository menus;
    private final RoomMenuRepository roomMenus;

    public RoomGridService(ObjectProvider<CatalogQuery> catalog, MenuRepository menus, RoomMenuRepository roomMenus) {
        this.catalog = catalog.getIfAvailable();
        this.menus = menus;
        this.roomMenus = roomMenus;
    }

    /** 카탈로그로 그리드를 만드는가 (false면 기존 대표 메뉴 20개). */
    public boolean usesCatalog() { return catalog != null; }

    /** 호출자의 트랜잭션 안에서 실행한다. 방에는 아직 기본 메뉴가 없어야 한다. */
    public void seed(BattleRoom room) {
        seed(room, Set.of());
    }

    /**
     * excludedFamilies: 기본 그리드에 넣지 않을 계열 (모임 직전 상위 메뉴의 계열 전체, 명세 §8).
     * 그 계열 대신 같은 대분류의 다른 계열로 채운다. 같은 방 코드·제외 집합이면 같은 결과다.
     */
    public void seed(BattleRoom room, Set<String> excludedFamilies) {
        if (catalog == null) {
            int position = 1;
            for (Menu menu : menus.findByDefaultPositionNotNullOrderByDefaultPosition()) {
                roomMenus.save(RoomMenu.fromCatalog(room.getId(), menu, MenuOrigin.DEFAULT, position++, null));
            }
            return;
        }
        Random random = new Random(RoomGridPlanner.seed(room.getCode(), catalog.version()));
        List<RoomGridPlanner.Card> cards = RoomGridPlanner.plan(catalog, random, excludedFamilies);
        Map<String, Long> ids = menuIds(cards);

        int position = 1;
        List<Option> options = new ArrayList<>();
        for (RoomGridPlanner.Card card : cards) {
            roomMenus.save(row(room, card, card.menu(), ids, position++, card.slot(), cardOrder(card)));
            for (int i = 0; i < card.options().size(); i++) {
                CatalogSnapshot.Menu option = card.options().get(i);
                if (!option.canonicalKey().equals(card.menu().canonicalKey())) options.add(new Option(card, option, i + 1));
            }
        }
        // 펼치기 후보는 카드 뒤 번호를 쓴다 (position은 방 안에서 유일해야 한다).
        for (Option o : options) roomMenus.save(row(room, o.card(), o.menu(), ids, position++, null, o.order()));
    }

    private record Option(RoomGridPlanner.Card card, CatalogSnapshot.Menu menu, int order) {}

    /** 펼침 계열이면 카드 메뉴의 펼치기 순서(카드도 후보 중 하나여야 한다, 명세 §6.5), 아니면 null. */
    private static Integer cardOrder(RoomGridPlanner.Card card) {
        if (!card.expandable()) return null;
        for (int i = 0; i < card.options().size(); i++) {
            if (card.options().get(i).canonicalKey().equals(card.menu().canonicalKey())) return i + 1;
        }
        throw new IllegalStateException("grid card " + card.menu().canonicalKey() + " is not one of its expand options");
    }

    private static RoomMenu row(BattleRoom room, RoomGridPlanner.Card card, CatalogSnapshot.Menu m,
                                Map<String, Long> ids, int position, Integer slot, Integer expandOrder) {
        return RoomMenu.grid(room.getId(), m.canonicalKey(), m.nameKo(), m.nameEn(), m.legacyCategory(),
                ids.get(m.canonicalKey()), position, card.family().familyKey(), card.category().name(), slot,
                card.family().fixed(), expandOrder);
    }

    private Map<String, Long> menuIds(List<RoomGridPlanner.Card> cards) {
        Set<String> keys = new HashSet<>();
        for (RoomGridPlanner.Card c : cards) {
            keys.add(c.menu().canonicalKey());
            c.options().forEach(o -> keys.add(o.canonicalKey()));
        }
        Map<String, Long> ids = new HashMap<>();
        for (Menu m : menus.findByCanonicalKeyIn(keys)) ids.put(m.getCanonicalKey(), m.getId());
        return ids;
    }
}
