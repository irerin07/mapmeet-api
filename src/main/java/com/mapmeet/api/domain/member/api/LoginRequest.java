package com.mapmeet.api.domain.member.api;

/** 로그인 요청 */
public record LoginRequest(String email, String password) {
}
