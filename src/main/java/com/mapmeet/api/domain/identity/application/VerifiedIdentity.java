package com.mapmeet.api.domain.identity.application;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;

import com.mapmeet.api.domain.member.domain.Gender;

/**
 * 본인인증 업체가 확인해 준 신원. CI는 원문이므로 저장하지 않고 해시만 저장한다.
 *
 * @param verifiedAt 본인인증을 마친 시각. 이때부터 VALID_FOR 동안만 가입에 쓸 수 있다
 */
public record VerifiedIdentity(String realName, Gender gender, LocalDate birthDate, String ci,
		LocalDateTime verifiedAt) {

	/** 본인인증 후 가입까지 허용하는 시간. 인증 ID가 새어 나가도 쓸 수 있는 시간을 줄인다 */
	public static final Duration VALID_FOR = Duration.ofMinutes(10);

	/** now가 인증 후 VALID_FOR를 넘었으면 만료 (정확히 VALID_FOR가 된 순간까지는 유효) */
	public boolean isExpiredAt(LocalDateTime now) {
		return now.isAfter(this.verifiedAt.plus(VALID_FOR));
	}

}
