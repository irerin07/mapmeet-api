package com.mapmeet.api.domain.identity.api;

import com.mapmeet.api.domain.identity.infra.MockIdentityVerificationClient;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * 프로토타입용 가짜 본인인증. 실제 업체에서는 앱이 업체 창에서 인증을 마치고 인증 ID를 받는데, 그 과정을 이 API 하나로 대신한다. 실제 업체를 붙이면
 * 이 컨트롤러와 MockIdentityVerificationClient를 함께 뺀다.
 */
@RestController
@RequiredArgsConstructor
public class MockIdentityVerificationController {

	private final MockIdentityVerificationClient mockIdentityVerificationClient;

	@PostMapping("/api/auth/identity-verifications/mock")
	@ResponseStatus(HttpStatus.CREATED)
	public MockVerificationResponse verify(@Valid @RequestBody MockVerificationRequest request) {
		return new MockVerificationResponse(this.mockIdentityVerificationClient.create(request.toIdentity()));
	}

}
