package com.todaymeokkit.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 길이·제어문자 등 세부 규칙은 Service(TextRules)에서 다시 검사한다. */
public record NicknameRequest(
        @NotBlank(message = "닉네임을 입력해 주세요.")
        @Size(max = 40, message = "닉네임은 2–20자로 입력해 주세요.")
        String nickname) {}
