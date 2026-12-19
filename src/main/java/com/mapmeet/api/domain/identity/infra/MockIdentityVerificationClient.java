package com.mapmeet.api.domain.identity.infra;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.mapmeet.api.domain.identity.application.IdentityVerificationClient;
import com.mapmeet.api.domain.identity.application.MockIdentity;
import com.mapmeet.api.domain.identity.application.MockIdentityIssuer;
import com.mapmeet.api.domain.identity.application.VerifiedIdentity;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * 가짜 본인인증. 실제 업체 대신 메모리에 인증 결과를 만들어 둔다 (서버를 다시 켜면 사라진다). 같은 휴대폰 번호는 같은 사람으로 보고 같은 CI를 준다.
 * local 프로필에서만 등록한다. 다른 프로필에서는 실제 업체 구현이 없으면 SignupService를 만들 수 없어 앱이 뜨지 않는다.
 */
@Profile("local")
@Component
public class MockIdentityVerificationClient implements IdentityVerificationClient, MockIdentityIssuer {

	private final Map<String, VerifiedIdentity> verifications = new ConcurrentHashMap<>();

	private final Clock clock;

	public MockIdentityVerificationClient(Clock clock) {
		this.clock = clock;
	}

	@Override
	public String create(MockIdentity identity) {
		LocalDateTime now = LocalDateTime.now(this.clock);
		// 만료된 인증은 더 쓸 일이 없으므로 새로 만들 때 함께 치워 메모리가 계속 늘지 않게 한다
		this.verifications.values().removeIf((verification) -> verification.isExpiredAt(now));

		String id = "mock-" + UUID.randomUUID();
		this.verifications.put(id, new VerifiedIdentity(identity.realName(), identity.gender(), identity.birthDate(),
				"MOCK-CI-" + identity.phoneNumber(), now));

		return id;
	}

	@Override
	public Optional<VerifiedIdentity> find(String identityVerificationId) {
		return Optional.ofNullable(this.verifications.get(identityVerificationId));
	}

}
