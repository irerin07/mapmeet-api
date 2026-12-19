package com.mapmeet.api.domain.identity.api;

import com.mapmeet.api.domain.identity.application.MockIdentityVerificationService;
import com.mapmeet.api.global.response.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * 프로토타입용 가짜 본인인증. 실제 업체에서는 앱이 업체 창에서 인증을 마치고 인증 ID를 받는데, 그 과정을 이 API 하나로 대신한다. 실제 업체를 붙이면
 * 이 컨트롤러와 MockIdentityVerificationService, MockIdentityIssuer,
 * MockIdentityVerificationClient를 함께 뺀다. 누구나 원하는 신원으로 인증을 통과하므로 local 프로필에서만 등록한다.
 */
@Profile("local")
@RestController
@RequiredArgsConstructor
public class MockIdentityVerificationController {

	private final MockIdentityVerificationService mockIdentityVerificationService;

	@PostMapping("/api/auth/identity-verifications/mock")
	@ResponseStatus(HttpStatus.CREATED)
	public ApiResponse<MockVerificationResponse> verify(@Valid @RequestBody MockVerificationRequest request) {
		return ApiResponse
			.of(new MockVerificationResponse(this.mockIdentityVerificationService.verify(request.toIdentity())));
	}

}
