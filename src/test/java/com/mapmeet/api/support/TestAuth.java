package com.mapmeet.api.support;

import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.global.security.JwtTokenProvider;

import org.springframework.test.web.servlet.request.RequestPostProcessor;

/**
 * API 테스트용 인증 도우미. 토큰은 TestClock 기준으로 발급된다.
 *
 * <pre>
 * mockMvc.perform(get("/api/meetings").with(auth.as(member)))
 * </pre>
 */
public class TestAuth {

	private final JwtTokenProvider jwtTokenProvider;

	public TestAuth(JwtTokenProvider jwtTokenProvider) {
		this.jwtTokenProvider = jwtTokenProvider;
	}

	public String accessToken(Member member) {
		return this.jwtTokenProvider.createAccessToken(member.getId(), member.getRole().name());
	}

	public String bearer(Member member) {
		return "Bearer " + accessToken(member);
	}

	/** 요청에 이 회원의 Authorization 헤더를 붙인다 */
	public RequestPostProcessor as(Member member) {
		String header = bearer(member);
		return (request) -> {
			request.addHeader("Authorization", header);
			return request;
		};
	}

}
