package com.mapmeet.api.global.security;

import java.io.IOException;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpHeaders;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Authorization: Bearer {토큰} 헤더가 있으면 검증해서 SecurityContext에 넣는다. 토큰이 없거나 잘못되면 그대로 통과시키고,
 * 접근 거부는 SecurityConfig의 규칙이 처리한다.
 */
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

	private static final String BEARER_PREFIX = "Bearer ";

	private final JwtTokenProvider tokenProvider;

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		String header = request.getHeader(HttpHeaders.AUTHORIZATION);
		if (header != null && header.startsWith(BEARER_PREFIX)) {
			tokenProvider.authenticate(header.substring(BEARER_PREFIX.length()))
				.ifPresent(auth -> SecurityContextHolder.getContext().setAuthentication(auth));
		}
		chain.doFilter(request, response);
	}

}
