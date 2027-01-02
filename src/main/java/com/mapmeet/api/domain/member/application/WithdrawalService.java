package com.mapmeet.api.domain.member.application;

import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.global.error.ApiException;
import com.mapmeet.api.global.error.ErrorCode;
import lombok.RequiredArgsConstructor;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/** 회원 탈퇴. 되돌릴 수 없으므로 남은 토큰만으로는 할 수 없게 비밀번호를 다시 확인한다 */
@Service
@RequiredArgsConstructor
public class WithdrawalService {

	private final MemberReader memberReader;

	private final PasswordEncoder passwordEncoder;

	private final WithdrawalCompleteService withdrawalCompleteService;

	/** 여기에는 트랜잭션을 걸지 않는다. 느린 비밀번호 비교 동안 DB 연결을 쥐면 다른 요청이 연결을 얻지 못한다 */
	public void withdraw(long memberId, String password) {
		Member member = this.memberReader.getActive(memberId);
		if (!this.passwordEncoder.matches(password, member.getPasswordHash())) {
			throw new ApiException(ErrorCode.WRONG_PASSWORD);
		}

		this.withdrawalCompleteService.withdraw(memberId, member.getPasswordHash());
	}

}
