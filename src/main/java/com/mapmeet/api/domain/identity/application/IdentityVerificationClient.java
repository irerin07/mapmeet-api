package com.mapmeet.api.domain.identity.application;

import java.util.Optional;

/**
 * 휴대폰 본인인증 조회. 앱이 본인인증을 마치고 받은 인증 ID로 확인된 신원을 가져온다. 프로토타입은 mock 구현을 쓰고, 실제 업체(포트원 등)는
 * 구현체만 바꿔 연결한다.
 */
public interface IdentityVerificationClient {

	Optional<VerifiedIdentity> find(String identityVerificationId);

}
