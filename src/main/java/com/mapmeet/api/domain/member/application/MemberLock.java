package com.mapmeet.api.domain.member.application;

import java.util.Optional;
import java.util.function.Supplier;

import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.domain.member.repository.MemberRepository;
import com.mapmeet.api.global.error.ApiException;
import com.mapmeet.api.global.error.ErrorCode;
import lombok.RequiredArgsConstructor;

import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.stereotype.Component;

/**
 * 같은 회원의 요청을 한 줄로 세운다 (개수를 세고 저장, 멱등키 확인). 다른 도메인의 서비스도 회원 잠금은 이것으로만 한다.
 * <p>
 * {@code lockActive}는 부르는 쪽 트랜잭션 안에서 <b>첫 DB 읽기</b>로 불러야 한다. 앞에 일반 조회가 있으면 그 시점의 스냅샷을 계속
 * 보게 되어, 잠금을 얻은 뒤에도 앞 요청이 커밋한 행이 보이지 않는다.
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
		return findActive(() -> this.memberRepository.findByIdForUpdate(memberId));
	}

	/**
	 * 이 회원의 기록을 저장하는 동안 탈퇴·정지되지 않게만 한다. 이렇게 잠근 요청끼리는 기다리지 않는다. 회원을 가리키는 행을 넣으면 DB가 외래 키를
	 * 확인하며 어차피 거는 잠금이라, 넣기 직전에 걸면 더 기다리게 하지 않는다. 이 잠금을 쥔 채 회원을 바꾸면 안 된다. 둘이 함께 바꾸려 하면 교착이
	 * 난다. 오류는 {@code lockActive}와 같다
	 */
	public Member lockActiveShared(long memberId) {
		return findActive(() -> this.memberRepository.findByIdForShare(memberId));
	}

	private static Member findActive(Supplier<Optional<Member>> lockingRead) {
		try {
			return lockingRead.get()
				.filter((member) -> !member.isWithdrawn())
				.orElseThrow(() -> new ApiException(ErrorCode.UNAUTHORIZED));
		}
		catch (PessimisticLockingFailureException ex) {
			throw new ApiException(ErrorCode.REQUEST_IN_PROGRESS);
		}
	}

	/**
	 * 이미 읽은 회원을 잠그고 최신 값으로 다시 채운다. 비밀번호 비교처럼 오래 걸리는 일을 잠그지 않고 먼저 한 뒤, 저장하기 직전에 회원이 그대로인지
	 * 확인할 때 쓴다. 첫 DB 읽기가 아니어도 되지만 <b>이 회원 행만</b> 최신이다. 뒤이은 다른 일반 조회는 여전히 옛 스냅샷을 본다. 3초 넘게
	 * 기다리면 409 {@code REQUEST_IN_PROGRESS}
	 */
	public void lockLatest(Member member) {
		refresh(() -> this.memberRepository.refreshForUpdate(member));
	}

	/** {@code lockLatest}와 같지만 {@code lockActiveShared}처럼 회원이 바뀌지 않게만 한다 */
	public void lockLatestShared(Member member) {
		refresh(() -> this.memberRepository.refreshForShare(member));
	}

	private static void refresh(Runnable lockingRead) {
		try {
			lockingRead.run();
		}
		catch (PessimisticLockingFailureException ex) {
			throw new ApiException(ErrorCode.REQUEST_IN_PROGRESS);
		}
	}

}
