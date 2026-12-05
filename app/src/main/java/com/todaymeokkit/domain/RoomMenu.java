package com.todaymeokkit.domain;

import jakarta.persistence.*;

/** 방 안의 후보 메뉴. 시작 후에는 카탈로그·모임 목록 변경의 영향을 받지 않는다. */
@Entity
@Table(name = "room_menu")
public class RoomMenu {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "room_id", nullable = false)
    private Long roomId;

    @Column(name = "catalog_menu_id")
    private Long catalogMenuId;

    @Column(name = "name_key", nullable = false, length = 120)
    private String nameKey;

    @Column(nullable = false, length = 60)
    private String name;

    @Column(name = "name_en", length = 100)
    private String nameEn;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MenuCategory category;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "enum('DEFAULT','GROUP','CSV','CATALOG','CUSTOM')")
    private MenuOrigin origin;

    @Column(nullable = false)
    private short position;

    protected RoomMenu() {}

    public static RoomMenu fromCatalog(Long roomId, Menu menu, MenuOrigin origin, int position) {
        RoomMenu m = new RoomMenu();
        m.roomId = roomId;
        m.catalogMenuId = menu.getId();
        m.nameKey = menu.getCanonicalKey();
        m.name = menu.getName();
        m.nameEn = menu.getNameEn();
        m.category = menu.getCategory();
        m.origin = origin;
        m.position = (short) position;
        return m;
    }

    public static RoomMenu custom(Long roomId, String nameKey, String name, MenuCategory category, int position) {
        RoomMenu m = new RoomMenu();
        m.roomId = roomId;
        m.nameKey = nameKey;
        m.name = name;
        m.category = category;
        m.origin = MenuOrigin.CUSTOM;
        m.position = (short) position;
        return m;
    }

    /** CSV 후보. 이름은 원문 그대로, 카탈로그와 같은 메뉴면 연결만 해 둔다. */
    public static RoomMenu csv(Long roomId, String nameKey, String name, MenuCategory category, Long catalogMenuId,
                               int position) {
        RoomMenu m = new RoomMenu();
        m.roomId = roomId;
        m.catalogMenuId = catalogMenuId;
        m.nameKey = nameKey;
        m.name = name;
        m.category = category;
        m.origin = MenuOrigin.CSV;
        m.position = (short) position;
        return m;
    }

    public Long getId() { return id; }
    public Long getRoomId() { return roomId; }
    public Long getCatalogMenuId() { return catalogMenuId; }
    public String getNameKey() { return nameKey; }
    public String getName() { return name; }
    public String getNameEn() { return nameEn; }
    public MenuCategory getCategory() { return category; }
    public MenuOrigin getOrigin() { return origin; }
    public short getPosition() { return position; }
}
