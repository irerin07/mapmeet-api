package com.mapmeet.api.domain.identity.infra;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.mapmeet.api.domain.identity.application.IdentityVerificationClient;
import com.mapmeet.api.domain.identity.application.MockIdentity;
import com.mapmeet.api.domain.identity.application.MockIdentityIssuer;
import com.mapmeet.api.domain.identity.application.VerifiedIdentity;

import org.springframework.stereotype.Component;

/**
 * 가짜 본인인증. 실제 업체 대신 메모리에 인증 결과를 만들어 둔다 (서버를 다시 켜면 사라진다). 같은 휴대폰 번호는 같은 사람으로 보고 같은 CI를 준다.
 */
@Component
public class MockIdentityVerificationClient implements IdentityVerificationClient, MockIdentityIssuer {

	private final Map<String, VerifiedIdentity> verifications = new ConcurrentHashMap<>();

	@Override
	public String create(MockIdentity identity) {
		String id = "mock-" + UUID.randomUUID();
		this.verifications.put(id, new VerifiedIdentity(identity.realName(), identity.gender(), identity.birthDate(),
				"MOCK-CI-" + identity.phoneNumber()));

		return id;
	}

	@Override
	public Optional<VerifiedIdentity> find(String identityVerificationId) {
		return Optional.ofNullable(this.verifications.get(identityVerificationId));
	}

}
