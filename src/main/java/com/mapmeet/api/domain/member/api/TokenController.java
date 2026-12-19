package com.mapmeet.api.domain.member.api;

import com.mapmeet.api.domain.member.application.LogoutService;
import com.mapmeet.api.domain.member.application.TokenRefreshService;
import com.mapmeet.api.global.response.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** 리프레시 토큰으로 하는 일. 앱은 재발급 요청을 한 번에 하나씩 보내야 한다 (동시에 보내면 재사용으로 보여 로그아웃된다) */
@RestController
@RequiredArgsConstructor
public class TokenController {

	private final TokenRefreshService tokenRefreshService;

	private final LogoutService logoutService;

	@PostMapping("/api/auth/refresh")
	public ApiResponse<TokenResponse> refresh(@Valid @RequestBody RefreshRequest request) {
		return ApiResponse.of(TokenResponse.from(this.tokenRefreshService.refresh(request.refreshToken())));
	}

	@PostMapping("/api/auth/logout")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void logout(@Valid @RequestBody RefreshRequest request) {
		this.logoutService.logout(request.refreshToken());
	}

}
