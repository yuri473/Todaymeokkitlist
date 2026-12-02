package com.todaymeokkit.domain;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** 메뉴 카탈로그 (대표 메뉴 20개 + Builder 적재분). */
@Entity
@Table(name = "menu")
public class Menu {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "canonical_key", nullable = false, unique = true, length = 120)
    private String canonicalKey;

    @Column(nullable = false, length = 60)
    private String name;

    @Column(name = "name_en", length = 100)
    private String nameEn;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MenuCategory category;

    @Column(name = "allergen_status", nullable = false, length = 10)
    private String allergenStatus;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "allergen_tags", nullable = false)
    private String allergenTags;

    @Column(name = "source_ref", nullable = false)
    private String sourceRef;

    @Column(name = "default_position")
    private Short defaultPosition;

    protected Menu() {}

    public Long getId() { return id; }
    public String getCanonicalKey() { return canonicalKey; }
    public String getName() { return name; }
    public String getNameEn() { return nameEn; }
    public MenuCategory getCategory() { return category; }
    public Short getDefaultPosition() { return defaultPosition; }
}
