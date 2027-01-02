package com.mapmeet.api.domain.member.api;

import com.mapmeet.api.domain.member.application.WithdrawalCompleteService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * 회원 탈퇴. 본문에 비밀번호를 받아야 해서 DELETE가 아니라 POST다 (DELETE 본문은 뜻이 정해져 있지 않다, RFC 9110 9.3.5절)
 */
@RestController
@RequiredArgsConstructor
public class WithdrawalController {

	private final WithdrawalCompleteService withdrawalCompleteService;

	@PostMapping("/api/me/withdrawal")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void withdraw(@AuthenticationPrincipal Long memberId, @Valid @RequestBody WithdrawalRequest request) {
		this.withdrawalCompleteService.withdraw(memberId);
	}

}
