package com.mapmeet.api.domain.member.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.support.RepositoryTestSupport;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;

/**
 * 회원 행 잠금은 잠깐 이 연결의 잠금 대기 한도를 3초로 줄인다. 연결은 풀로 돌아가 다른 기능이 쓰므로, 잠금 뒤에는 기본값으로 돌아와 있어야 한다.
 */
class MemberLockRepositoryTest extends RepositoryTestSupport {

	@Autowired
	MemberRepository memberRepository;

	@Test
	void 잠금_조회는_회원을_돌려주고_연결의_잠금_대기_한도를_기본값으로_되돌린다() {
		Member member = fixtures.member();

		assertThat(this.memberRepository.findByIdForUpdate(member.getId())).get()
			.extracting(Member::getId)
			.isEqualTo(member.getId());
		assertThat(sessionLockWaitTimeout()).isEqualTo(globalLockWaitTimeout()).isNotEqualTo(3L);
	}

	@Test
	void 없는_회원이면_비어_있고_한도는_기본값으로_되돌린다() {
		assertThat(this.memberRepository.findByIdForUpdate(Long.MAX_VALUE)).isEmpty();
		assertThat(sessionLockWaitTimeout()).isEqualTo(globalLockWaitTimeout());
	}

	private long sessionLockWaitTimeout() {
		return ((Number) em.createNativeQuery("select @@session.innodb_lock_wait_timeout").getSingleResult())
			.longValue();
	}

	private long globalLockWaitTimeout() {
		return ((Number) em.createNativeQuery("select @@global.innodb_lock_wait_timeout").getSingleResult())
			.longValue();
	}

}
