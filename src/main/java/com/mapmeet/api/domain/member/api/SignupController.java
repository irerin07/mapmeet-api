package com.mapmeet.api.domain.member.api;

import java.util.Locale;

import com.mapmeet.api.domain.member.application.SignupCommand;
import com.mapmeet.api.domain.member.application.SignupService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class SignupController {

	private final SignupService signupService;

	@PostMapping("/api/auth/signup")
	@ResponseStatus(HttpStatus.CREATED)
	public SignupResponse signup(@Valid @RequestBody SignupRequest request) {
		return new SignupResponse(this.signupService.signup(request.toCommand()));
	}

	/**
	 * 가입 요청. 이메일은 앞뒤 공백을 지우고 소문자로 바꾼 뒤 검사한다.
	 * <ul>
	 * <li>비밀번호: 8~64자, 영문과 숫자를 1자 이상씩. 공백 없는 ASCII 특수문자는 써도 된다</li>
	 * <li>닉네임: 2~12자, 완성형 한글·영문·숫자</li>
	 * </ul>
	 */
	public record SignupRequest(@NotBlank String identityVerificationId, @NotBlank @Email String email,
			@NotNull @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d)[\\x21-\\x7E]{8,64}$",
					message = "비밀번호는 영문과 숫자를 포함해 8~64자로 입력해 주세요.") String password,
			@NotNull @Pattern(regexp = "^[가-힣A-Za-z0-9]{2,12}$",
					message = "닉네임은 한글·영문·숫자로 2~12자까지 입력해 주세요.") String nickname) {

		public SignupRequest {
			email = (email != null) ? email.strip().toLowerCase(Locale.ROOT) : null;
		}

		SignupCommand toCommand() {
			return new SignupCommand(this.identityVerificationId, this.email, this.password, this.nickname);
		}

	}

	public record SignupResponse(long memberId) {
	}

}
