package com.mapmeet.api.domain.meeting.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import com.mapmeet.api.domain.meeting.domain.CancelRequest;
import com.mapmeet.api.domain.meeting.domain.CancelTally;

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

	/** 참가자의 동의를 받는 중인 모임인지. 시간이 다 됐는데 아직 결과를 내지 못한 요청도 센다 */
	default boolean existsPending(long meetingId) {
		return findPending(meetingId).isPresent();
	}

	/** 시간이 다 됐는데 아직 결과를 내지 못한 요청이 있는 모임인지 */
	default boolean existsExpired(long meetingId, LocalDateTime now) {
		return findPending(meetingId).filter((request) -> request.isExpiredAt(now)).isPresent();
	}

	/** 시간이 다 됐는데 아직 결과를 내지 못한 요청이 있는 모임의 ID. 먼저 요청한 순. 종료된 모임에 남은 요청도 찾는다 */
	@Query("""
			select r.meeting.id from CancelRequest r
			where r.status = com.mapmeet.api.domain.meeting.domain.CancelRequestStatus.PENDING
			  and r.expiresAt <= :now
			order by r.id
			""")
	List<Long> findMeetingIdsOfExpired(@Param("now") LocalDateTime now);

	/** 다른 모임의 요청 ID를 이 모임 주소로 보내면 없는 요청으로 본다 */
	Optional<CancelRequest> findByIdAndMeetingId(long id, long meetingId);

	/** 이 모임의 마지막 취소 요청. 거절된 뒤 다시 요청하면 여러 개가 쌓인다 */
	Optional<CancelRequest> findFirstByMeetingIdOrderByIdDesc(long meetingId);

	/** 지금까지의 표. 방장을 뺀, 지금 승인된 참가자만 센다. 투표한 뒤 나간 사람은 대상에서도 표에서도 빠진다 */
	@Query("""
			select new com.mapmeet.api.domain.meeting.domain.CancelTally(
			       count(p), count(case when v.agree = true then 1 end), count(case when v.agree = false then 1 end))
			from Participation p
			left join CancelVote v on v.member = p.member and v.cancelRequest.id = :cancelRequestId
			where p.meeting.id = :meetingId
			  and p.role = com.mapmeet.api.domain.meeting.domain.ParticipationRole.PARTICIPANT
			  and p.status = com.mapmeet.api.domain.meeting.domain.ParticipationStatus.APPROVED
			""")
	CancelTally tally(@Param("meetingId") long meetingId, @Param("cancelRequestId") long cancelRequestId);

}
