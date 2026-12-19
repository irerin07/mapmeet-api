package com.mapmeet.api.domain.member.api;

import java.util.Locale;
import java.util.Set;

import com.mapmeet.api.domain.member.application.SignupCommand;
import com.mapmeet.api.domain.member.domain.AgreementType;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 가입 요청. 이메일은 앞뒤 공백을 지우고 소문자로 바꾼 뒤 검사한다. 길이 제한은 DB 컬럼 길이와 같다 (넘으면 저장 단계에서 500이 된다).
 * <ul>
 * <li>비밀번호: 8~64자, 영문과 숫자를 1자 이상씩. 공백 없는 ASCII 특수문자는 써도 된다</li>
 * <li>닉네임: 2~12자, 완성형 한글·영문·숫자</li>
 * <li>agreements: 동의한 항목. 필수 항목이 빠졌는지는 서비스가 검사한다</li>
 * </ul>
 */
public record SignupRequest(@NotBlank String identityVerificationId,
		@NotBlank @Email @Size(max = 255, message = "이메일은 255자까지 입력할 수 있습니다.") String email,
		@NotNull @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d)[\\x21-\\x7E]{8,64}$",
				message = "비밀번호는 영문과 숫자를 포함해 8~64자로 입력해 주세요.") String password,
		@NotNull @Pattern(regexp = "^[가-힣A-Za-z0-9]{2,12}$",
				message = "닉네임은 한글·영문·숫자로 2~12자까지 입력해 주세요.") String nickname,
		@NotNull Set<AgreementType> agreements) {

	public SignupRequest {
		email = (email != null) ? email.strip().toLowerCase(Locale.ROOT) : null;
	}

	SignupCommand toCommand() {
		return new SignupCommand(this.identityVerificationId, this.email, this.password, this.nickname,
				this.agreements);
	}

}
