package com.mapmeet.api.domain.member.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 재발급·로그아웃 요청. 로그인 때 받은 리프레시 토큰 원문 (무작위 256비트의 Base64 URL, 43자). 더 긴 값은 해시를 계산하기 전에 막는다
 */
public record RefreshRequest(@NotBlank @Size(max = 43) String refreshToken) {
}
