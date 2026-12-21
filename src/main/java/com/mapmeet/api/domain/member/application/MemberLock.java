package com.mapmeet.api.domain.member.application;

import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.domain.member.domain.MemberStatus;
import com.mapmeet.api.domain.member.repository.MemberRepository;
import com.mapmeet.api.global.error.ApiException;
import com.mapmeet.api.global.error.ErrorCode;
import lombok.RequiredArgsConstructor;

import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.stereotype.Component;

/**
 * 같은 회원의 요청을 한 줄로 세운다 (개수를 세고 저장, 멱등키 확인). 다른 도메인의 서비스도 회원 잠금은 이것으로만 한다.
 * <p>
 * 부르는 쪽 트랜잭션 안에서 <b>첫 DB 읽기</b>로 불러야 한다. 앞에 일반 조회가 있으면 그 시점의 스냅샷을 계속 보게 되어, 잠금을 얻은 뒤에도 앞
 * 요청이 커밋한 행이 보이지 않는다.
 */
@Component
@RequiredArgsConstructor
public class MemberLock {

	private final MemberRepository memberRepository;

	/**
	 * 활동 중인 회원의 행을 잠그고 돌려준다. 없거나 탈퇴한 회원이면 401 {@code UNAUTHORIZED}(남은 토큰으로 온 요청). 같은 회원의
	 * 앞 요청이 3초 넘게 잠금을 쥐고 있으면 기다리지 않고 409 {@code REQUEST_IN_PROGRESS} (화면은 같은 멱등키로 다시 보내면
	 * 된다)
	 */
	public Member lockActive(long memberId) {
		try {
			return this.memberRepository.findByIdForUpdate(memberId)
				.filter((member) -> member.getStatus() != MemberStatus.WITHDRAWN)
				.orElseThrow(() -> new ApiException(ErrorCode.UNAUTHORIZED));
		}
		catch (PessimisticLockingFailureException ex) {
			throw new ApiException(ErrorCode.REQUEST_IN_PROGRESS);
		}
	}

}
