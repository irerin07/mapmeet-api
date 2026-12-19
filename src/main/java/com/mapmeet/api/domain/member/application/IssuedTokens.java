package com.mapmeet.api.domain.member.application;

/** 로그인·재발급으로 내준 토큰. refreshToken은 원문이며 DB에는 해시만 남는다 */
public record IssuedTokens(String accessToken, String refreshToken) {
}
