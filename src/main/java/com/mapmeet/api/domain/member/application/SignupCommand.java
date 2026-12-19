package com.mapmeet.api.domain.member.application;

import java.util.Set;

import com.mapmeet.api.domain.member.domain.AgreementType;

/** 회원가입 입력. 신원 정보는 본인인증 ID로만 받는다. agreements는 회원이 동의한 항목 */
public record SignupCommand(String identityVerificationId, String email, String password, String nickname,
		Set<AgreementType> agreements) {
}
