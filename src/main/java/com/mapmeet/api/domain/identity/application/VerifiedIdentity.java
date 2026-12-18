package com.mapmeet.api.domain.identity.application;

import java.time.LocalDate;

import com.mapmeet.api.domain.member.domain.Gender;

/** 본인인증 업체가 확인해 준 신원. CI는 원문이므로 저장하지 않고 해시만 저장한다 */
public record VerifiedIdentity(String realName, Gender gender, LocalDate birthDate, String ci) {
}
