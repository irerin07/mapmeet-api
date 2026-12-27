package com.mapmeet.api.domain.member.api;

import com.mapmeet.api.domain.member.application.SignupResult;

/** 가입 결과. 만들어진 회원 ID와 자동 로그인 토큰 (로그인 응답과 같은 토큰) */
public record SignupResponse(long memberId, String accessToken, String refreshToken) {

	static SignupResponse from(SignupResult result) {
		return new SignupResponse(result.memberId(), result.tokens().accessToken(), result.tokens().refreshToken());
	}

}
