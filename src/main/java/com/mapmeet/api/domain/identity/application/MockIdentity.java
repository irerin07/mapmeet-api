package com.mapmeet.api.domain.identity.application;

import java.time.LocalDate;

import com.mapmeet.api.domain.member.domain.Gender;

/** mock 본인인증에 넣는 신원. 같은 휴대폰 번호는 같은 사람(같은 CI)으로 본다 */
public record MockIdentity(String realName, Gender gender, LocalDate birthDate, String phoneNumber) {
}
