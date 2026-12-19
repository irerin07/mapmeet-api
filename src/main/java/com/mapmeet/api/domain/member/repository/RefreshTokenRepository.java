package com.mapmeet.api.domain.member.repository;

import java.time.LocalDateTime;
import java.util.Optional;

import com.mapmeet.api.domain.member.domain.RefreshToken;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {

	Optional<RefreshToken> findByTokenHash(String tokenHash);

	/**
	 * 아직 쓰지 않은 토큰만 사용됨으로 바꾼다. 0이면 다른 요청이 먼저 썼다 (동시 재발급 = 재사용). 이어서 같은 트랜잭션에서 회원을 읽어 새 토큰을
	 * 발급하므로 영속성 컨텍스트는 비우지 않는다.
	 */
	@Modifying(flushAutomatically = true)
	@Query("update RefreshToken t set t.usedAt = :now where t.id = :id and t.usedAt is null")
	int markUsedIfUnused(@Param("id") long id, @Param("now") LocalDateTime now);

	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query("delete from RefreshToken t where t.familyId = :familyId")
	int deleteByFamilyId(@Param("familyId") String familyId);

}
