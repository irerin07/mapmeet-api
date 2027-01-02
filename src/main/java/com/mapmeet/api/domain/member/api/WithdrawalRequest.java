package com.mapmeet.api.domain.member.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 탈퇴 요청. 로그인처럼 비밀번호 형식은 다시 검사하지 않고 길이만 막는다 */
public record WithdrawalRequest(@NotBlank @Size(max = 64, message = "비밀번호는 64자까지 입력할 수 있습니다.") String password) {

}
