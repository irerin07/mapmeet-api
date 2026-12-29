package com.mapmeet.api.domain.member.api;

import org.springframework.security.crypto.password.PasswordEncoder;

/** 비밀번호를 비교하거나 해시를 계산하기 직전에 다른 일을 끼워 넣는다 */
record InterruptedPasswordEncoder(PasswordEncoder real, Runnable beforeMatches,
		Runnable beforeEncode) implements PasswordEncoder {

	@Override
	public String encode(CharSequence rawPassword) {
		this.beforeEncode.run();

		return this.real.encode(rawPassword);
	}

	@Override
	public boolean matches(CharSequence rawPassword, String encodedPassword) {
		this.beforeMatches.run();

		return this.real.matches(rawPassword, encodedPassword);
	}

}
