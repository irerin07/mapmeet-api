package com.mapmeet.api.domain.member.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/** 비밀번호 재설정 요청. 회원은 본인인증 결과(CI)로 찾으므로 이메일은 받지 않는다. 새 비밀번호 형식은 가입과 같다 */
public record PasswordResetRequest(@NotBlank String identityVerificationId,
		@NotNull @Pattern(regexp = PasswordFormat.REGEX, message = PasswordFormat.MESSAGE) String newPassword) {
}
