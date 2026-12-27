package com.mapmeet.api.domain.member.repository;

import java.time.LocalDateTime;

import com.mapmeet.api.domain.member.domain.RejoinRestriction;

import org.springframework.data.jpa.repository.JpaRepository;

public interface RejoinRestrictionRepository extends JpaRepository<RejoinRestriction, Long> {

	/** 제한 종료 시각(expires_at)이 지금보다 뒤면 아직 제한 중이다 */
	boolean existsByCiHashAndExpiresAtAfter(String ciHash, LocalDateTime now);

}
