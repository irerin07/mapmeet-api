package com.mapmeet.api.domain.identity.api;

import java.time.LocalDate;

import com.mapmeet.api.domain.identity.application.MockIdentity;
import com.mapmeet.api.domain.member.domain.Gender;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** 가짜 본인인증 요청. 휴대폰 번호는 010으로 시작하는 숫자 11자리 */
public record MockVerificationRequest(@NotBlank @Size(max = 50) String realName, @NotNull Gender gender,
		@NotNull @Past LocalDate birthDate, @NotNull @Pattern(regexp = "^010\\d{8}$",
				message = "휴대폰 번호는 010으로 시작하는 숫자 11자리로 입력해 주세요.") String phoneNumber) {

	MockIdentity toIdentity() {
		return new MockIdentity(this.realName.strip(), this.gender, this.birthDate, this.phoneNumber);
	}

}
