package com.mapmeet.api.domain.meeting.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.meeting.domain.OverdueApplication;
import com.mapmeet.api.domain.meeting.domain.Participation;
import com.mapmeet.api.domain.meeting.domain.ParticipationStatus;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ParticipationRepository extends JpaRepository<Participation, Long>, MyMeetingRepository,
		ApplicantRepository, ParticipationDecisionRepository {

	/** 다른 모임의 신청 ID를 이 모임 주소로 보내면 없는 신청으로 본다 */
	Optional<Participation> findByIdAndMeetingId(long id, long meetingId);

	/** 이 모임에 신청한 적이 있는지. 거절·취소·자동 거절된 신청도 센다 */
	boolean existsByMeetingIdAndMemberId(long meetingId, long memberId);

	/** 한 회원이 한 모임에 낸 신청 중 승인을 기다리거나 승인된 것. 많아야 1개다 (uk_participation_active) */
	@Query("""
			select p from Participation p
			where p.meeting.id = :meetingId
			  and p.member.id = :memberId
			  and p.status in (com.mapmeet.api.domain.meeting.domain.ParticipationStatus.REQUESTED,
			                   com.mapmeet.api.domain.meeting.domain.ParticipationStatus.APPROVED)
			""")
	Optional<Participation> findInProgress(@Param("meetingId") long meetingId, @Param("memberId") long memberId);

	/**
	 * 한 회원이 한 모임에 낸 신청의 상태. 거절·취소한 신청도 행이 남아 있다. 자동 거절된 신청은 재신청을 막지 않으므로 뺀다. 신청 마감이 지난 승인
	 * 대기도 곧 자동 거절되므로 함께 뺀다
	 */
	@Query("""
			select p.status from Participation p
			join p.meeting m
			where m.id = :meetingId
			  and p.member.id = :memberId
			  and p.autoRejected = false
			  and (p.status <> com.mapmeet.api.domain.meeting.domain.ParticipationStatus.REQUESTED
			       or m.cancelDeadlineAt > :now)
			""")
	List<ParticipationStatus> findStatusesExceptAutoRejected(@Param("meetingId") long meetingId,
			@Param("memberId") long memberId, @Param("now") LocalDateTime now);

	/** 신청 마감 시각이 됐는데 아직 승인 대기인 신청. 먼저 신청한 순. 종료된 모임에 남은 신청도 찾는다 */
	@Query("""
			select new com.mapmeet.api.domain.meeting.domain.OverdueApplication(p.id, m.id)
			from Participation p
			join p.meeting m
			where p.status = com.mapmeet.api.domain.meeting.domain.ParticipationStatus.REQUESTED
			  and m.cancelDeadlineAt <= :now
			order by p.id
			""")
	List<OverdueApplication> findOverdueApplications(@Param("now") LocalDateTime now);

	/** {@link #findOverdueApplications}와 같은 신청을 한 모임에서만 찾는다 */
	@Query("""
			select new com.mapmeet.api.domain.meeting.domain.OverdueApplication(p.id, m.id)
			from Participation p
			join p.meeting m
			where p.status = com.mapmeet.api.domain.meeting.domain.ParticipationStatus.REQUESTED
			  and m.cancelDeadlineAt <= :now
			  and m.id = :meetingId
			order by p.id
			""")
	List<OverdueApplication> findOverdueApplicationsOf(@Param("meetingId") long meetingId,
			@Param("now") LocalDateTime now);

	/**
	 * {@link #findOverdueApplications}와 같은 신청을 이 회원이 남긴 모임. 여럿을 잠글 때 순서가 같도록 번호 순으로 돌려준다
	 */
	@Query("""
			select m.id from Participation p
			join p.meeting m
			where p.status = com.mapmeet.api.domain.meeting.domain.ParticipationStatus.REQUESTED
			  and m.cancelDeadlineAt <= :now
			  and p.member.id = :memberId
			order by m.id
			""")
	List<Long> findMeetingIdsWithOverdueApplicationOf(@Param("memberId") long memberId,
			@Param("now") LocalDateTime now);

	/** 이 회원이 지금 이 모임의 승인된 참가자인지. 방장은 참가자로 보지 않는다 */
	@Query("""
			select count(p) > 0 from Participation p
			where p.meeting.id = :meetingId
			  and p.member.id = :memberId
			  and p.role = com.mapmeet.api.domain.meeting.domain.ParticipationRole.PARTICIPANT
			  and p.status = com.mapmeet.api.domain.meeting.domain.ParticipationStatus.APPROVED
			""")
	boolean existsApprovedParticipant(@Param("meetingId") long meetingId, @Param("memberId") long memberId);

	/** 이 모임에서 승인을 기다리는 신청의 ID. 먼저 신청한 순 */
	@Query("""
			select p.id from Participation p
			where p.meeting.id = :meetingId
			  and p.status = com.mapmeet.api.domain.meeting.domain.ParticipationStatus.REQUESTED
			order by p.id
			""")
	List<Long> findWaitingIds(@Param("meetingId") long meetingId);

	/** 이 모임에 승인을 기다리는 신청이 있는지. 신청 마감이 지났는데 아직 자동 거절하지 못한 것도 센다 */
	@Query("""
			select count(p) > 0 from Participation p
			where p.meeting.id = :meetingId
			  and p.status = com.mapmeet.api.domain.meeting.domain.ParticipationStatus.REQUESTED
			""")
	boolean existsWaitingApplication(@Param("meetingId") long meetingId);

	/**
	 * 이 회원이 열었거나 참가하거나 신청한 모임 중 아직 끝나지 않은 것이 있는지. 하나라도 있으면 탈퇴할 수 없다. 신청 마감이 지난 승인 대기와 자동
	 * 종료할 때가 된 모임은 주기 작업이 돌기 전이어도 이미 거절되고 끝난 것으로 본다
	 */
	default boolean existsUnfinished(long memberId, LocalDateTime now) {
		return existsInActiveMeetingMetAfter(memberId, Meeting.autoEndCutoff(now), now);
	}

	/** 이 시각(metAfter)보다 늦게 집합하는 모집중·마감 모임에 승인됐거나, 마감 전의 승인을 기다리는지 (방장도 승인된 참가로 센다) */
	@Query("""
			select count(p) > 0 from Participation p
			join p.meeting m
			where p.member.id = :memberId
			  and m.status in (com.mapmeet.api.domain.meeting.domain.MeetingStatus.RECRUITING,
			                   com.mapmeet.api.domain.meeting.domain.MeetingStatus.FULL)
			  and m.meetAt > :metAfter
			  and (p.status = com.mapmeet.api.domain.meeting.domain.ParticipationStatus.APPROVED
			       or (p.status = com.mapmeet.api.domain.meeting.domain.ParticipationStatus.REQUESTED
			           and m.cancelDeadlineAt > :now))
			""")
	boolean existsInActiveMeetingMetAfter(@Param("memberId") long memberId, @Param("metAfter") LocalDateTime metAfter,
			@Param("now") LocalDateTime now);

}
