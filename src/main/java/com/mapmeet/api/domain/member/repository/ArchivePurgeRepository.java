package com.mapmeet.api.domain.member.repository;

/** 보관 기간이 끝난 탈퇴 회원 정보 지우기 */
public interface ArchivePurgeRepository {

	/**
	 * 보관 정보를 지운다. 이미 없으면 0을 돌려준다. 다른 요청이 3초 넘게 잡고 있으면
	 * {@code PessimisticLockingFailureException}이 난다. 한 명 때문에 나머지 회원의 파기가 오래 멈추지 않게 하려는
	 * 것이다
	 */
	int deleteArchive(long memberId);

}
