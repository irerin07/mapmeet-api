package com.mapmeet.api.domain.member.application;

/** 가입 결과. 가입하면 바로 로그인된 상태가 되도록 토큰을 함께 발급한다 */
public record SignupResult(long memberId, IssuedTokens tokens) {
}
