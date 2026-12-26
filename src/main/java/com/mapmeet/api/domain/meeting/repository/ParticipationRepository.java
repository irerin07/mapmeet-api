package com.mapmeet.api.domain.meeting.repository;

import java.util.List;
import java.util.Optional;

import com.mapmeet.api.domain.meeting.domain.Participation;
import com.mapmeet.api.domain.meeting.domain.ParticipationStatus;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ParticipationRepository
		extends JpaRepository<Participation, Long>, MyMeetingRepository, ApplicantRepository {

	/** 다른 모임의 신청 ID를 이 모임 주소로 보내면 없는 신청으로 본다 */
	Optional<Participation> findByIdAndMeetingId(long id, long meetingId);

	/** 한 회원이 한 모임에 낸 신청 중 승인을 기다리거나 승인된 것. 많아야 1개다 (uk_participation_active) */
	@Query("""
			select p from Participation p
			where p.meeting.id = :meetingId
			  and p.member.id = :memberId
			  and p.status in (com.mapmeet.api.domain.meeting.domain.ParticipationStatus.REQUESTED,
			                   com.mapmeet.api.domain.meeting.domain.ParticipationStatus.APPROVED)
			""")
	Optional<Participation> findInProgress(@Param("meetingId") long meetingId, @Param("memberId") long memberId);

	/** 한 회원이 한 모임에 낸 모든 신청의 상태. 거절·취소한 신청도 행이 남아 있다 */
	@Query("select p.status from Participation p where p.meeting.id = :meetingId and p.member.id = :memberId")
	List<ParticipationStatus> findStatuses(@Param("meetingId") long meetingId, @Param("memberId") long memberId);

}
