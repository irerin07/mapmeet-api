package com.mapmeet.api.domain.member.api;

import com.mapmeet.api.domain.member.application.IssuedTokens;

/** 로그인·재발급 응답. 리프레시 토큰은 앱이 안전한 저장소(Keychain 등)에 보관한다 */
public record TokenResponse(String accessToken, String refreshToken) {

	static TokenResponse from(IssuedTokens tokens) {
		return new TokenResponse(tokens.accessToken(), tokens.refreshToken());
	}

}
