package com.mapmeet.api.domain.meeting.repository;

import java.util.Optional;

import com.mapmeet.api.domain.meeting.domain.CancelRequest;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CancelRequestRepository extends JpaRepository<CancelRequest, Long> {

	/** 이 모임에서 아직 승인·거절되지 않은 취소 요청. 많아야 1개다 (uk_cancel_request_pending) */
	@Query("""
			select r from CancelRequest r
			where r.meeting.id = :meetingId
			  and r.status = com.mapmeet.api.domain.meeting.domain.CancelRequestStatus.PENDING
			""")
	Optional<CancelRequest> findPending(@Param("meetingId") long meetingId);

}
