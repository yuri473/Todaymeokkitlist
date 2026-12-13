package com.todaymeokkit.duel.photo;

import java.util.List;

/** 메뉴 이름으로 사진 후보를 찾는 공급자. 실패하면 예외 대신 빈 목록을 돌려준다(배틀 진행을 막지 않음). */
public interface PhotoSearch {
    /** thumbnail: 화면에 쓸 작은 사진 주소(https), link: 원본 출처 페이지 주소. */
    record Found(String thumbnail, String link) {}

    List<Found> search(String query);
}
