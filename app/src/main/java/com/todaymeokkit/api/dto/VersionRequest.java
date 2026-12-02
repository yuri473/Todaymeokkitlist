package com.todaymeokkit.api.dto;

/** 클라이언트가 본 stateVersion. 다르면 409 STATE_CHANGED. 생략 가능. */
public record VersionRequest(Integer stateVersion) {}
