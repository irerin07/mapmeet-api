package com.mapmeet.api.domain.member.application;

/** 회원가입 입력. 신원 정보는 본인인증 ID로만 받는다 */
public record SignupCommand(String identityVerificationId, String email, String password, String nickname) {
}
