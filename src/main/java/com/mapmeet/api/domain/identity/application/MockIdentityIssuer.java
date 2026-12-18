package com.mapmeet.api.domain.identity.application;

/**
 * 가짜 본인인증 결과를 만든다. 프로토타입 전용이라 실제 업체에는 이 역할이 없다 (실제 업체를 붙이면 이 인터페이스와 구현체를 함께 뺀다).
 */
public interface MockIdentityIssuer {

	/** 인증 결과를 만들고 인증 ID를 돌려준다 */
	String create(MockIdentity identity);

}
