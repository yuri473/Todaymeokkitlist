package com.todaymeokkit.api.dto;

import jakarta.validation.constraints.Size;

/**
 * 게스트는 닉네임 필수, 계정은 비우면 기본 표시명을 쓴다.
 * 방 만들기에서는 groupId로 내 메뉴 목록을 고를 수 있다(계정·현재 멤버만).
 * 길이·제어문자 등 세부 규칙은 Service(TextRules)에서 다시 검사한다.
 */
public record NicknameRequest(
        @Size(max = 40, message = "닉네임은 2–20자로 입력해 주세요.")
        String nickname,
        String groupId) {}
