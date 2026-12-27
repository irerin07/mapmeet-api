package com.mapmeet.api.domain.member.api;

/** 가입과 비밀번호 재설정이 함께 쓰는 비밀번호 형식. 10~64자, 영문과 숫자를 1자 이상씩. 공백 없는 ASCII 특수문자는 써도 된다 */
final class PasswordFormat {

	static final String REGEX = "^(?=.*[A-Za-z])(?=.*\\d)[\\x21-\\x7E]{10,64}$";

	static final String MESSAGE = "비밀번호는 영문과 숫자를 포함해 10~64자로 입력해 주세요.";

	private PasswordFormat() {
	}

}
