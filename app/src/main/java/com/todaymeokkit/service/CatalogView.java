package com.todaymeokkit.service;

import java.util.List;

/**
 * 1차 메뉴 검색 결과. exactMatch=true면 입력한 이름이 이미 있는 메뉴(별칭 포함)와 같아서 직접 추가가 필요 없다.
 * inRoom=true면 방 메뉴 ID로 제안, false면 카탈로그 메뉴라 이름으로 제안한다.
 */
public record CatalogView(List<Item> items, int page, boolean hasNext, boolean exactMatch) {
    public record Item(String roomMenuId, String name, String nameEn, String category, boolean inRoom) {}
}
