package com.todaymeokkit.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** groupId(모임 목록 선택)는 5단계에서 추가한다. */
public record SettingsRequest(
        @NotBlank(message = "방 제목을 입력해 주세요.")
        @Size(max = 80, message = "방 제목은 2–40자로 입력해 주세요.")
        String title,
        Integer stateVersion) {}
