package com.mapmeet.api.global.security;

/** 토큰은 맞지만 그 회원이 지금도 이용할 수 있는지 */
public enum AccountAccess {

	ALLOWED,

	/** 영구 정지된 회원 */
	BANNED,

	/** 탈퇴했거나 없는 회원 */
	GONE

}
