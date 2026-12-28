package com.mapmeet.api.domain.member.repository;

import java.util.Optional;

import com.mapmeet.api.domain.member.domain.Member;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MemberRepository extends JpaRepository<Member, Long>, MemberLockRepository {

	Optional<Member> findByEmail(String email);

	Optional<Member> findByCiHash(String ciHash);

	/**
	 * 비밀번호가 확인한 값 그대로일 때만 비밀번호를 바꾼다. 0이면 그사이 탈퇴했다(탈퇴하면 비운다). 다른 요청이 쓴 컬럼은 건드리지 않는다
	 */
	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query("update Member m set m.passwordHash = :newPasswordHash "
			+ "where m.id = :id and m.passwordHash = :checkedPasswordHash")
	int changePasswordIfUnchanged(@Param("id") long id, @Param("checkedPasswordHash") String checkedPasswordHash,
			@Param("newPasswordHash") String newPasswordHash);

}
