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

    /** 기본 그리드 행만: 계열(family_key)·대분류(DisplayCategory 이름)·대분류 안 칸 번호(카드만)·펼치기 순서. */
    @Column(name = "family_key", length = 40)
    private String familyKey;

    @Column(name = "display_category", length = 20)
    private String displayCategory;

    @Column(name = "grid_slot")
    private Short gridSlot;

    @Column(name = "fixed_family")
    private Boolean fixedFamily;

    @Column(name = "expand_order")
    private Short expandOrder;

    protected RoomMenu() {}

    /**
     * 기본 그리드의 카드(gridSlot 있음) 또는 펼치기 후보(gridSlot 없음). 모든 참가자가 같은 행을 본다(명세 §6.4).
     * catalogMenuId는 카탈로그가 아직 DB에 반영되지 않았으면 null이다(name_key = canonical_key로 연결).
     */
    public static RoomMenu grid(Long roomId, String canonicalKey, String name, String nameEn, MenuCategory category,
                                Long catalogMenuId, int position, String familyKey, String displayCategory,
                                Integer gridSlot, boolean fixedFamily, Integer expandOrder) {
        RoomMenu m = new RoomMenu();
        m.roomId = roomId;
        m.catalogMenuId = catalogMenuId;
        m.nameKey = canonicalKey;
        m.name = name;
        m.nameEn = nameEn;
        m.category = category;
        m.origin = MenuOrigin.DEFAULT;
        m.position = (short) position;
        m.familyKey = familyKey;
        m.displayCategory = displayCategory;
        m.gridSlot = gridSlot == null ? null : gridSlot.shortValue();
        m.fixedFamily = fixedFamily;
        m.expandOrder = expandOrder == null ? null : expandOrder.shortValue();
        return m;
    }

    /** familyKey: 카탈로그 계열 (MenuCatalog.familyKey). 모르면 null. */
    public static RoomMenu fromCatalog(Long roomId, Menu menu, MenuOrigin origin, int position, String familyKey) {
        RoomMenu m = new RoomMenu();
        m.familyKey = familyKey;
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

    /**
     * 검색·직접 입력이 카탈로그 메뉴로 연결된 후보 (origin CATALOG). 이름·분류는 카탈로그 값을 스냅샷으로 남긴다.
     * catalogMenuId는 같은 DB의 menu.id이고, 카탈로그가 아직 DB에 반영되지 않았으면 null이다(name_key로 연결).
     */
    public static RoomMenu catalogPick(Long roomId, String canonicalKey, String name, String nameEn, MenuCategory category,
                                       Long catalogMenuId, int position, String familyKey) {
        RoomMenu m = new RoomMenu();
        m.familyKey = familyKey;
        m.roomId = roomId;
        m.catalogMenuId = catalogMenuId;
        m.nameKey = canonicalKey;
        m.name = name;
        m.nameEn = nameEn;
        m.category = category;
        m.origin = MenuOrigin.CATALOG;
        m.position = (short) position;
        return m;
    }

    /** 모임 직전 방의 후보를 그대로 옮긴다: 실제 세부 메뉴명·분류·계열 스냅샷 (명세 §8, 랜덤 변형 없음). */
    public static RoomMenu recent(Long roomId, RoomMenu source, int position) {
        RoomMenu m = new RoomMenu();
        m.roomId = roomId;
        m.catalogMenuId = source.catalogMenuId;
        m.nameKey = source.nameKey;
        m.name = source.name;
        m.nameEn = source.nameEn;
        m.category = source.category;
        m.origin = MenuOrigin.RECENT;
        m.position = (short) position;
        m.familyKey = source.familyKey;
        m.displayCategory = source.displayCategory;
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
                               int position, String familyKey) {
        RoomMenu m = new RoomMenu();
        m.familyKey = familyKey;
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
    public String getFamilyKey() { return familyKey; }
    public String getDisplayCategory() { return displayCategory; }
    public Short getGridSlot() { return gridSlot; }
    public Boolean getFixedFamily() { return fixedFamily; }
    public Short getExpandOrder() { return expandOrder; }
}
