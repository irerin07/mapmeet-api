package com.mapmeet.api.domain.member.application;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

import com.mapmeet.api.domain.identity.application.CiHasher;
import com.mapmeet.api.domain.identity.application.IdentityVerificationClient;
import com.mapmeet.api.domain.identity.application.VerifiedIdentity;
import com.mapmeet.api.domain.member.domain.AgreementType;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.domain.member.domain.MemberAgreement;
import com.mapmeet.api.domain.member.repository.MemberAgreementRepository;
import com.mapmeet.api.domain.member.repository.MemberRepository;
import com.mapmeet.api.domain.member.repository.RejoinRestrictionRepository;
import com.mapmeet.api.global.error.ApiException;
import com.mapmeet.api.global.error.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.hibernate.exception.ConstraintViolationException;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 회원가입. 실명·성별·생년월일은 본인인증 결과만 믿는다. 가입하면 바로 로그인된 상태가 되도록 새 로그인 묶음의 토큰을 발급한다 */
@Service
@RequiredArgsConstructor
public class SignupService {

	/** 만 19세 미만 가입 차단 (생일 당일부터 가입 가능) */
	private static final int ADULT_AGE = 19;

	private final Clock clock;

	private final IdentityVerificationClient identityVerificationClient;

	private final CiHasher ciHasher;

	private final PasswordEncoder passwordEncoder;

	private final MemberRepository memberRepository;

	private final RejoinRestrictionRepository rejoinRestrictionRepository;

	private final MemberAgreementRepository memberAgreementRepository;

	private final TokenIssuer tokenIssuer;

	@Transactional
	public SignupResult signup(SignupCommand command) {
		if (command.password().equalsIgnoreCase(command.email())) {
			throw new ApiException(ErrorCode.PASSWORD_SAME_AS_EMAIL);
		}

		if (!command.agreements().containsAll(AgreementType.requiredTypes())) {
			throw new ApiException(ErrorCode.REQUIRED_AGREEMENT_MISSING);
		}

		VerifiedIdentity identity = this.identityVerificationClient.find(command.identityVerificationId())
			.orElseThrow(() -> new ApiException(ErrorCode.IDENTITY_VERIFICATION_NOT_FOUND));
		if (identity.isExpiredAt(LocalDateTime.now(this.clock))) {
			throw new ApiException(ErrorCode.IDENTITY_VERIFICATION_EXPIRED);
		}

		if (adultFrom(identity.birthDate()).isAfter(LocalDate.now(this.clock))) {
			throw new ApiException(ErrorCode.UNDERAGE);
		}

		String ciHash = this.ciHasher.hash(identity.ci());
		if (this.rejoinRestrictionRepository.existsByCiHashAndExpiresAtAfter(ciHash, LocalDateTime.now(this.clock))) {
			throw new ApiException(ErrorCode.REJOIN_RESTRICTED);
		}

		Member member = Member.builder()
			.email(command.email())
			.passwordHash(this.passwordEncoder.encode(command.password()))
			.realName(identity.realName())
			.gender(identity.gender())
			.birthDate(identity.birthDate())
			.ciHash(ciHash)
			.nickname(command.nickname())
			.build();

		try {
			this.memberRepository.saveAndFlush(member);
		}
		catch (DataIntegrityViolationException ex) {
			throw duplicateError(ex);
		}

		LocalDateTime now = LocalDateTime.now(this.clock);
		this.memberAgreementRepository
			.saveAll(command.agreements().stream().map((type) -> MemberAgreement.agree(member, type, now)).toList());

		IssuedTokens tokens = this.tokenIssuer.issue(member, UUID.randomUUID().toString());

		return new SignupResult(member.getId(), tokens);
	}

	/**
	 * 중복 검사는 DB 유니크 제약에 맡긴다. 먼저 조회하고 저장하면 동시에 가입할 때 둘 다 통과할 수 있기 때문이다. 이메일·닉네임은 대소문자를
	 * 구분하지 않는 콜레이션이라 "Andy"와 "andy"도 같은 값으로 걸린다.
	 */
	private static RuntimeException duplicateError(DataIntegrityViolationException ex) {
		String constraint = (ex.getCause() instanceof ConstraintViolationException violation)
				? String.valueOf(violation.getConstraintName()) : "";

		if (constraint.endsWith("uk_member_ci_hash")) {
			return new ApiException(ErrorCode.ALREADY_REGISTERED);
		}

		if (constraint.endsWith("uk_member_email")) {
			return new ApiException(ErrorCode.DUPLICATE_EMAIL);
		}

		if (constraint.endsWith("uk_member_nickname")) {
			return new ApiException(ErrorCode.DUPLICATE_NICKNAME);
		}

		return ex;
	}

	/**
	 * 만 19세가 되는 날. 2월 29일생은 생일이 없는 해에 2월 말일이 지난 3월 1일로 본다 (민법 제160조). Java의 plusYears는 2월
	 * 28일로 맞추므로 하루 늦춘다.
	 */
	private static LocalDate adultFrom(LocalDate birthDate) {
		LocalDate birthday = birthDate.plusYears(ADULT_AGE);
		return (birthday.getDayOfMonth() == birthDate.getDayOfMonth()) ? birthday : birthday.plusDays(1);
	}

}
