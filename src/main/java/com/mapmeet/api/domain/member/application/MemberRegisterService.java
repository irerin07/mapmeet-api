package com.mapmeet.api.domain.member.application;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Set;
import java.util.UUID;

import com.mapmeet.api.domain.member.domain.AgreementType;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.domain.member.domain.MemberAgreement;
import com.mapmeet.api.domain.member.repository.MemberAgreementRepository;
import com.mapmeet.api.domain.member.repository.MemberRepository;
import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 가입 조건을 확인한 회원을 동의 기록·토큰과 함께 저장한다. 비밀번호 해시는 {@code SignupService}가 이 트랜잭션 밖에서 먼저 계산한다
 */
@Service
@RequiredArgsConstructor
public class MemberRegisterService {

	private final Clock clock;

	private final MemberRepository memberRepository;

	private final MemberAgreementRepository memberAgreementRepository;

	private final TokenIssuer tokenIssuer;

	@Transactional
	public SignupResult register(Member member, Set<AgreementType> agreements) {
		this.memberRepository.saveAndFlush(member);

		LocalDateTime now = LocalDateTime.now(this.clock);
		this.memberAgreementRepository
			.saveAll(agreements.stream().map((type) -> MemberAgreement.agree(member, type, now)).toList());

		IssuedTokens tokens = this.tokenIssuer.issue(member, UUID.randomUUID().toString());

		return new SignupResult(member.getId(), tokens);
	}

}
