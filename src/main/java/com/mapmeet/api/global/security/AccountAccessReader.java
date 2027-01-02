package com.mapmeet.api.global.security;

/** 로그인한 요청마다 회원이 지금도 이용할 수 있는지 본다. 공통 모듈은 도메인을 모르므로 필요한 일만 정하고 회원 도메인이 구현한다 */
public interface AccountAccessReader {

	AccountAccess accessOf(long memberId);

}
