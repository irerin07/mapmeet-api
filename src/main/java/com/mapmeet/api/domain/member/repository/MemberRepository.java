package com.mapmeet.api.domain.member.repository;

import java.util.Optional;

import com.mapmeet.api.domain.member.domain.Member;
import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MemberRepository extends JpaRepository<Member, Long> {

	Optional<Member> findByEmail(String email);

	Optional<Member> findByCiHash(String ciHash);

	/**
	 * 회원 행을 잠그고 읽는다 (SELECT ... FOR UPDATE). 같은 회원의 요청이 동시에 들어와도 개수를 세고 저장하는 일을 한 번에 하나씩
	 * 하게 한다. 트랜잭션의 첫 조회로 불러야 이어지는 조회가 다른 요청이 커밋한 행을 본다.
	 */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select m from Member m where m.id = :id")
	Optional<Member> findByIdForUpdate(@Param("id") Long id);

}
