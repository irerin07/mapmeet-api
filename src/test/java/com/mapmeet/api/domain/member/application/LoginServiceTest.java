package com.mapmeet.api.domain.member.application;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.util.Optional;

import com.mapmeet.api.domain.member.repository.MemberRepository;
import com.mapmeet.api.domain.member.repository.RefreshTokenRepository;
import com.mapmeet.api.global.error.ApiException;
import com.mapmeet.api.global.security.JwtProperties;
import com.mapmeet.api.global.security.JwtTokenProvider;
import com.mapmeet.api.global.security.RefreshTokenGenerator;
import org.junit.jupiter.api.Test;

import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * DB가 필요 없는 로그인 규칙. 응답 시간은 측정하면 불안정하므로, 시간을 쓰는 원인(비밀번호 해시 비교)이 실행되는지를 확인한다.
 */
class LoginServiceTest {

	@Test
	void 없는_이메일이어도_비밀번호_해시_비교를_한_번_해서_응답_시간으로_가입_여부를_알_수_없다() {
		PasswordEncoder passwordEncoder = spy(PasswordEncoderFactories.createDelegatingPasswordEncoder());
		MemberRepository memberRepository = mock(MemberRepository.class);
		when(memberRepository.findByEmail("nobody@test.dev")).thenReturn(Optional.empty());
		LoginService loginService = new LoginService(Clock.systemUTC(), mock(JwtProperties.class),
				mock(JwtTokenProvider.class), new RefreshTokenGenerator(), passwordEncoder, memberRepository,
				mock(RefreshTokenRepository.class));

		assertThatThrownBy(() -> loginService.login("nobody@test.dev", "password1!")).isInstanceOf(ApiException.class);
		verify(passwordEncoder, times(1)).matches(eq("password1!"), anyString());
	}

}
