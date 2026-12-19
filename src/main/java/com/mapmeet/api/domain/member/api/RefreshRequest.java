package com.mapmeet.api.domain.member.api;

import jakarta.validation.constraints.NotBlank;

/** 재발급·로그아웃 요청. 로그인 때 받은 리프레시 토큰 원문 */
public record RefreshRequest(@NotBlank String refreshToken) {
}
