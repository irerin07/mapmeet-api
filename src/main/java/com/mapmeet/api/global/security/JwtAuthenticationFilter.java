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
 * 접근 거부는 SecurityConfig의 규칙이 처리한다. 토큰이 맞아도 그사이 탈퇴한 회원이면 로그인하지 않은 요청으로 본다.
 */
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

	private static final String BEARER_PREFIX = "Bearer ";

	private final JwtTokenProvider tokenProvider;

	private final AccountAccessReader accountAccessReader;

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		String header = request.getHeader(HttpHeaders.AUTHORIZATION);
		if (header != null && header.startsWith(BEARER_PREFIX)) {
			this.tokenProvider.authenticate(header.substring(BEARER_PREFIX.length())).ifPresent(this::logIn);
		}

		chain.doFilter(request, response);
	}

	private void logIn(Authentication authentication) {
		if (this.accountAccessReader.accessOf((Long) authentication.getPrincipal()) == AccountAccess.ALLOWED) {
			SecurityContextHolder.getContext().setAuthentication(authentication);
		}
	}

}
