package com.todaymeokkit.api.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 방 설정 (PUT R/settings): title, groupId(nullable).
 * groupId 키를 보내지 않으면 목록은 그대로, null이면 대표 메뉴로 되돌린다.
 */
public class SettingsRequest {
    @NotBlank(message = "방 제목을 입력해 주세요.")
    @Size(max = 80, message = "방 제목은 2–40자로 입력해 주세요.")
    private String title;
    private Integer stateVersion;
    private String groupId;
    @JsonIgnore private boolean groupIdPresent;

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public Integer getStateVersion() { return stateVersion; }
    public void setStateVersion(Integer stateVersion) { this.stateVersion = stateVersion; }
    public String getGroupId() { return groupId; }
    public void setGroupId(String groupId) { this.groupId = groupId; this.groupIdPresent = true; }
    public boolean groupIdPresent() { return groupIdPresent; }
}
