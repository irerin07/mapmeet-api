package com.mapmeet.api.domain.identity.application;

import lombok.RequiredArgsConstructor;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

/** 프로토타입용 가짜 본인인증. local 프로필에서만 등록한다 */
@Profile("local")
@Service
@RequiredArgsConstructor
public class MockIdentityVerificationService {

	private final MockIdentityIssuer mockIdentityIssuer;

	/** 가짜 본인인증 결과를 만들고 가입에 쓸 인증 ID를 돌려준다 */
	public String verify(MockIdentity identity) {
		return this.mockIdentityIssuer.create(identity);
	}

}
