package com.mapmeet.api.domain.member.api;

import java.util.Locale;

/** 로그인 요청. 이메일은 가입 때처럼 앞뒤 공백을 지우고 소문자로 바꾼다 */
public record LoginRequest(String email, String password) {

	public LoginRequest {
		email = (email != null) ? email.strip().toLowerCase(Locale.ROOT) : null;
	}

}
