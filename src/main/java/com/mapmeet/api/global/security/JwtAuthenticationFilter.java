package com.mapmeet.api.global.security;

import java.io.IOException;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpHeaders;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Authorization: Bearer {토큰} 헤더가 있으면 검증해서 SecurityContext에 넣는다. 토큰이 없거나 잘못되면 그대로 통과시키고,
 * 접근 거부는 SecurityConfig의 규칙이 처리한다. 토큰이 맞아도 그사이 탈퇴하거나 영구 정지된 회원이면 로그인하지 않은 요청으로 본다.
 */
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

	private static final String BEARER_PREFIX = "Bearer ";

	private final JwtTokenProvider tokenProvider;

	private final AccountAccessReader accountAccessReader;

	private final SecurityErrorHandler errorHandler;

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		try {
			authenticate(request);
		}
		catch (RuntimeException ex) {
			this.errorHandler.handleFailure(request, response, ex);

			return;
		}

		chain.doFilter(request, response);
	}

	private void authenticate(HttpServletRequest request) {
		String header = request.getHeader(HttpHeaders.AUTHORIZATION);
		if (header != null && header.startsWith(BEARER_PREFIX)) {
			this.tokenProvider.authenticate(header.substring(BEARER_PREFIX.length()))
				.ifPresent((authentication) -> logIn(request, authentication));
		}
	}

	/** 영구 정지된 회원은 여기서 바로 거절하지 않고 표시만 남긴다. 로그인이 필요 없는 API는 그대로 쓸 수 있어야 한다 */
	private void logIn(HttpServletRequest request, Authentication authentication) {
		AccountAccess access = this.accountAccessReader.accessOf((Long) authentication.getPrincipal());
		if (access == AccountAccess.ALLOWED) {
			SecurityContextHolder.getContext().setAuthentication(authentication);
		}

		if (access == AccountAccess.BANNED) {
			request.setAttribute(SecurityErrorHandler.BANNED_ATTRIBUTE, true);
		}
	}

}
