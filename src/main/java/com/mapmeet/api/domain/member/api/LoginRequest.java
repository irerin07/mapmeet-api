package com.mapmeet.api.domain.member.api;

import java.util.Locale;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 로그인 요청. 이메일은 가입 때처럼 앞뒤 공백을 지우고 소문자로 바꾼다. 비밀번호는 형식(영문·숫자 조합)을 다시 검사하지 않고 길이만 막는다. 최대 길이는
 * 가입 때 최대(SignupRequest, 64자)와 같게 맞춘다.
 */
public record LoginRequest(@NotBlank @Size(max = 255, message = "이메일은 255자까지 입력할 수 있습니다.") String email,
		@NotBlank @Size(max = 64, message = "비밀번호는 64자까지 입력할 수 있습니다.") String password) {

	public LoginRequest {
		email = (email != null) ? email.strip().toLowerCase(Locale.ROOT) : null;
	}

}
