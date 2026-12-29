package com.mapmeet.api.domain.member.repository;

import java.util.Optional;

import com.mapmeet.api.domain.member.domain.Member;

/** 회원 행 잠금. 다른 곳에서는 직접 쓰지 않고 {@code MemberLock}을 거친다 */
public interface MemberLockRepository {

	/**
	 * 회원 행을 잠그고 읽는다 (SELECT ... FOR UPDATE). 같은 회원의 요청이 동시에 들어와도 개수를 세고 저장하는 일을 한 번에 하나씩
	 * 하게 한다. 트랜잭션의 첫 조회로 불러야 이어지는 조회가 다른 요청이 커밋한 행을 본다.
	 * <p>
	 * 잠금은 3초까지만 기다린다. 넘으면 {@code PessimisticLockingFailureException}이 난다. 오래 기다리는 요청이 DB
	 * 연결을 쥐고 있어 다른 회원의 요청까지 막지 않게 하려는 것이다.
	 */
	Optional<Member> findByIdForUpdate(Long id);

	/**
	 * 다른 요청이 회원을 바꾸지 못하게만 잠그고 읽는다 (SELECT ... FOR SHARE). 이렇게 읽는 요청끼리는 기다리지 않는다. 잠금 대기는
	 * {@code findByIdForUpdate}와 같다
	 */
	Optional<Member> findByIdForShare(Long id);

	/**
	 * 이미 읽은 회원의 행을 잠그고, 다른 요청이 그사이 커밋한 최신 값으로 다시 채운다. 잠금 대기는 {@code findByIdForUpdate}와
	 * 같다.
	 */
	void refreshForUpdate(Member member);

	/** {@code refreshForUpdate}와 같지만 {@code findByIdForShare}처럼 바뀌지 않게만 잠근다 */
	void refreshForShare(Member member);

}
