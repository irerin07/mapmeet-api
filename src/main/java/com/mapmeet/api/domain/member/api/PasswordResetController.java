package com.mapmeet.api.domain.member.api;

import com.mapmeet.api.domain.member.application.PasswordResetService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** 비밀번호를 잊은 회원이 본인인증을 다시 하고 새 비밀번호를 설정한다. 로그인하지 않은 상태에서 부른다 */
@RestController
@RequiredArgsConstructor
public class PasswordResetController {

	private final PasswordResetService passwordResetService;

	@PostMapping("/api/auth/password-reset")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void reset(@Valid @RequestBody PasswordResetRequest request) {
		this.passwordResetService.reset(request.identityVerificationId(), request.newPassword());
	}

}
