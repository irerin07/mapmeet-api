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
import com.mapmeet.api.domain.member.repository.RejoinRestrictionRepository;
import com.mapmeet.api.global.error.ApiException;
import com.mapmeet.api.global.error.ErrorCode;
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

	private final RejoinRestrictionRepository rejoinRestrictionRepository;

	private final MemberRepository memberRepository;

	private final MemberAgreementRepository memberAgreementRepository;

	private final TokenIssuer tokenIssuer;

	/**
	 * 재가입 제한 중이면 403. {@code register}도 확인하지만 회원을 넣은 뒤라, 이미 제한된 사람은 여기서 먼저 거른다. 넣었다가 되돌리면
	 * 같은 사람이 연타한 가입끼리 교착이 난다. {@code register}의 트랜잭션 안에서 부르면 탈퇴 전의 스냅샷을 보게 되므로 밖에서 부른다
	 */
	public void checkNotRestricted(String ciHash) {
		if (this.rejoinRestrictionRepository.existsByCiHashAndExpiresAtAfter(ciHash, LocalDateTime.now(this.clock))) {
			throw new ApiException(ErrorCode.REJOIN_RESTRICTED);
		}
	}

	@Transactional
	public SignupResult register(Member member, Set<AgreementType> agreements) {
		LocalDateTime now = LocalDateTime.now(this.clock);
		// 같은 사람이 탈퇴하는 중이면 저장이 유니크 제약에서 탈퇴를 기다린다. 그 탈퇴가 남긴 재가입 제한도 보도록 저장한 뒤에 확인한다. 앞에 다른
		// 조회를 두면 탈퇴 전의 스냅샷을 계속 보게 된다
		this.memberRepository.saveAndFlush(member);
		if (this.rejoinRestrictionRepository.existsByCiHashAndExpiresAtAfter(member.getCiHash(), now)) {
			throw new ApiException(ErrorCode.REJOIN_RESTRICTED);
		}

		this.memberAgreementRepository
			.saveAll(agreements.stream().map((type) -> MemberAgreement.agree(member, type, now)).toList());

		IssuedTokens tokens = this.tokenIssuer.issue(member, UUID.randomUUID().toString());

		return new SignupResult(member.getId(), tokens);
	}

}
