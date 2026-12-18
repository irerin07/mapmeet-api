package com.mapmeet.api.domain.identity.api;

import java.time.LocalDate;

import com.mapmeet.api.domain.identity.infra.MockIdentity;
import com.mapmeet.api.domain.identity.infra.MockIdentityVerificationClient;
import com.mapmeet.api.domain.member.domain.Gender;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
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
		String id = this.mockIdentityVerificationClient.create(new MockIdentity(request.realName().strip(),
				request.gender(), request.birthDate(), request.phoneNumber()));
		return new MockVerificationResponse(id);
	}

	public record MockVerificationRequest(@NotBlank @Size(max = 50) String realName, @NotNull Gender gender,
			@NotNull @Past LocalDate birthDate, @NotNull @Pattern(regexp = "^010\\d{8}$",
					message = "휴대폰 번호는 010으로 시작하는 숫자 11자리로 입력해 주세요.") String phoneNumber) {
	}

	public record MockVerificationResponse(String identityVerificationId) {
	}

}
