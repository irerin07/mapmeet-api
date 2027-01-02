package com.mapmeet.api.domain.member.repository;

import java.time.LocalDateTime;
import java.util.List;

import com.mapmeet.api.domain.member.domain.RejoinRestriction;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.NativeQuery;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RejoinRestrictionRepository extends JpaRepository<RejoinRestriction, Long> {

	/** 제한 종료 시각(expires_at)이 지금보다 뒤면 아직 제한 중이다 */
	boolean existsByCiHashAndExpiresAtAfter(String ciHash, LocalDateTime now);

	/** 끝난 제한의 CI 해시. 가입을 막는지 보는 {@code existsByCiHashAndExpiresAtAfter}와 반대 조건이다 */
	@Query("select r.ciHash from RejoinRestriction r where r.expiresAt <= :now")
	List<String> findEndedCiHashes(@Param("now") LocalDateTime now);

	/**
	 * 이 사람의 제한이 끝났으면 지운다. 찾은 뒤 지우기까지 다시 제한됐으면 그대로 둔다. {@code saveOrExtend}처럼 CI 해시로 찾아야
	 * 같은 순서로 잠근다. 종료 시각으로 한꺼번에 지우면 탈퇴와 서로 기다린다
	 */
	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query("delete from RejoinRestriction r where r.ciHash = :ciHash and r.expiresAt <= :now")
	int deleteEnded(@Param("ciHash") String ciHash, @Param("now") LocalDateTime now);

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
