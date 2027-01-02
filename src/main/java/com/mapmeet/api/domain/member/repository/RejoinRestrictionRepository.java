package com.mapmeet.api.domain.member.repository;

import java.time.LocalDateTime;

import com.mapmeet.api.domain.member.domain.RejoinRestriction;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.NativeQuery;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RejoinRestrictionRepository extends JpaRepository<RejoinRestriction, Long> {

	/** 제한 종료 시각(expires_at)이 지금보다 뒤면 아직 제한 중이다 */
	boolean existsByCiHashAndExpiresAtAfter(String ciHash, LocalDateTime now);

	/** 끝난 제한을 지운다. 가입을 막는지 보는 {@code existsByCiHashAndExpiresAtAfter}와 반대 조건이다 */
	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query("delete from RejoinRestriction r where r.expiresAt <= :now")
	int deleteEnded(@Param("now") LocalDateTime now);

	/** 재가입 제한을 남긴다. 같은 CI의 제한이 남아 있으면 사유를 바꾸고 둘 중 늦은 종료 시각을 쓴다 */
	default void saveOrExtend(RejoinRestriction restriction) {
		saveOrExtend(restriction.getCiHash(), restriction.getReason().name(), restriction.getExpiresAt());
	}

	/** 읽고 나서 저장하면 그사이 끝난 제한을 지우는 주기 작업과 엇갈릴 수 있어 한 문장으로 쓴다 */
	@Modifying(flushAutomatically = true)
	@NativeQuery("""
			insert into rejoin_restriction (ci_hash, reason, expires_at)
			values (:ciHash, :reason, :expiresAt) as new
			on duplicate key update reason = new.reason,
			    expires_at = greatest(rejoin_restriction.expires_at, new.expires_at)
			""")
	int saveOrExtend(@Param("ciHash") String ciHash, @Param("reason") String reason,
			@Param("expiresAt") LocalDateTime expiresAt);

}
