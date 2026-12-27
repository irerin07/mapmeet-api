package com.mapmeet.api.domain.identity.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import java.time.Clock;

import com.mapmeet.api.domain.identity.application.CiHasher;
import com.mapmeet.api.domain.identity.application.IdentityVerificationClient;
import com.mapmeet.api.domain.identity.application.MockIdentityVerificationService;
import com.mapmeet.api.domain.identity.infra.MockIdentityVerificationClient;
import com.mapmeet.api.domain.member.application.SignupService;
import com.mapmeet.api.domain.member.repository.MemberAgreementRepository;
import com.mapmeet.api.domain.member.repository.MemberRepository;
import com.mapmeet.api.domain.member.repository.RejoinRestrictionRepository;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.NoSuchBeanDefinitionException;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * 가짜 본인인증은 누구나 원하는 신원으로 인증을 통과하게 하므로 local 프로필에서만 등록한다. DB가 필요 없어 스프링 컨텍스트 일부만 띄워 확인한다.
 */
class MockIdentityVerificationProfileTest {

	private final ApplicationContextRunner runner = new ApplicationContextRunner()
		.withBean(Clock.class, Clock::systemDefaultZone)
		.withUserConfiguration(MockIdentityVerificationController.class, MockIdentityVerificationService.class,
				MockIdentityVerificationClient.class);

	@Test
	void local이_아닌_프로필에서는_가짜_본인인증이_등록되지_않는다() {
		this.runner.withPropertyValues("spring.profiles.active=prod")
			.run((context) -> assertThat(context).hasNotFailed()
				.doesNotHaveBean(MockIdentityVerificationController.class)
				.doesNotHaveBean(MockIdentityVerificationService.class)
				.doesNotHaveBean(MockIdentityVerificationClient.class));
	}

	@Test
	void local_프로필에서는_가짜_본인인증이_등록된다() {
		this.runner.withPropertyValues("spring.profiles.active=local")
			.run((context) -> assertThat(context).hasNotFailed()
				.hasSingleBean(MockIdentityVerificationController.class)
				.hasSingleBean(MockIdentityVerificationService.class)
				.hasSingleBean(MockIdentityVerificationClient.class));
	}

	@Test
	void local이_아닌_프로필에서_실제_본인인증_구현이_없으면_앱이_뜨지_않는다() {
		this.runner.withUserConfiguration(SignupService.class)
			.withBean(CiHasher.class, () -> mock(CiHasher.class))
			.withBean(PasswordEncoder.class, () -> mock(PasswordEncoder.class))
			.withBean(MemberRepository.class, () -> mock(MemberRepository.class))
			.withBean(RejoinRestrictionRepository.class, () -> mock(RejoinRestrictionRepository.class))
			.withBean(MemberAgreementRepository.class, () -> mock(MemberAgreementRepository.class))
			.withPropertyValues("spring.profiles.active=prod")
			.run((context) -> assertThat(context).hasFailed()
				.getFailure()
				.rootCause()
				.isInstanceOf(NoSuchBeanDefinitionException.class)
				.hasMessageContaining(IdentityVerificationClient.class.getName()));
	}

}
