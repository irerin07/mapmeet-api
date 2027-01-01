package com.mapmeet.api.domain.meeting.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.meeting.domain.RecentAgreedCancels;
import com.mapmeet.api.domain.meeting.domain.RecentCancels;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.NativeQuery;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MeetingRepository
		extends JpaRepository<Meeting, Long>, MeetingMapRepository, MeetingLockRepository, MeetingEndRepository {

	/**
	 * 1인당 진행 중 모임 3개 제한에 쓰는 개수. 진행 중 = 모집중·마감이면서 체크인 마감 시각이 지나지 않은 모임. 종료를 누르지 않아 자동
	 * 종료(모임 일시 48시간 뒤)를 기다리는 모임은 세지 않는다.
	 */
	@Query("""
			select count(m) from Meeting m
			where m.host.id = :hostId
			  and m.status in (com.mapmeet.api.domain.meeting.domain.MeetingStatus.RECRUITING,
			                   com.mapmeet.api.domain.meeting.domain.MeetingStatus.FULL)
			  and m.checkinEndAt > :now
			""")
	long countActiveHostedMeetings(@Param("hostId") Long hostId, @Param("now") LocalDateTime now);

	/** 같은 방장이 같은 집합 시각에 모집중·마감 모임을 이미 가지고 있는지. 방장은 같은 시각에 두 모임에 있을 수 없다 */
	@Query("""
			select count(m) > 0 from Meeting m
			where m.host.id = :hostId
			  and m.meetAt = :meetAt
			  and m.status in (com.mapmeet.api.domain.meeting.domain.MeetingStatus.RECRUITING,
			                   com.mapmeet.api.domain.meeting.domain.MeetingStatus.FULL)
			""")
	boolean existsActiveHostedMeetingAt(@Param("hostId") Long hostId, @Param("meetAt") LocalDateTime meetAt);

	/** 이 회원이 이 모임의 방장인지. 방장은 바뀌지 않으므로 모임을 잠그지 않고 봐도 된다. 없는 모임이면 false */
	boolean existsByIdAndHostId(long id, long hostId);

	/** 이 방장이 최근 24시간 안에 취소한 참가자 없는 모임의 수. 과도한 취소로 개설을 막을지 정할 때 쓴다 */
	default long countRecentCancelsWithoutParticipants(Long hostId, LocalDateTime now) {
		return countCancelsWithoutParticipantsAfter(hostId, RecentCancels.windowStart(now));
	}

	/** 이 시각보다 뒤에 취소한 참가자 없는 모임의 수. 동의나 운영자가 취소한 모임은 세지 않는다 */
	@Query("""
			select count(m) from Meeting m
			where m.host.id = :hostId
			  and m.cancelType = com.mapmeet.api.domain.meeting.domain.CancelType.NO_PARTICIPANTS
			  and m.canceledAt > :after
			""")
	long countCancelsWithoutParticipantsAfter(@Param("hostId") Long hostId, @Param("after") LocalDateTime after);

	/** 이 방장이 최근 30일 안에 참가자의 동의를 받아 취소한 모임의 수. 잦은 취소로 개설을 막을지 정할 때 쓴다 */
	default long countRecentCancelsByAgreement(Long hostId, LocalDateTime now) {
		return countCancelsByAgreementAfter(hostId, RecentAgreedCancels.windowStart(now));
	}

	/** 이 시각보다 뒤에 동의로 취소한 모임의 수. 참가자 없이 취소했거나 운영자가 취소한 모임은 세지 않는다 */
	@Query("""
			select count(m) from Meeting m
			where m.host.id = :hostId
			  and m.cancelType = com.mapmeet.api.domain.meeting.domain.CancelType.AGREED
			  and m.canceledAt > :after
			""")
	long countCancelsByAgreementAfter(@Param("hostId") Long hostId, @Param("after") LocalDateTime after);

	/** 방장이 종료하지 않아 자동 종료할 모임의 ID */
	default List<Long> findIdsToEndAutomatically(LocalDateTime now) {
		return findActiveIdsMetBy(Meeting.autoEndCutoff(now));
	}

	/** 이 시각까지 집합한 모임 중 아직 모집중·마감인 것 */
	@Query("""
			select m.id from Meeting m
			where m.status in (com.mapmeet.api.domain.meeting.domain.MeetingStatus.RECRUITING,
			                   com.mapmeet.api.domain.meeting.domain.MeetingStatus.FULL)
			  and m.meetAt <= :cutoff
			order by m.id
			""")
	List<Long> findActiveIdsMetBy(@Param("cutoff") LocalDateTime cutoff);

	/** 상세 화면용. 방장·장소·카테고리를 함께 읽는다 (open-in-view를 끄므로 트랜잭션 밖에서 지연 로딩할 수 없다) */
	@Query("""
			select m from Meeting m
			join fetch m.host
			join fetch m.place
			join fetch m.category
			where m.id = :id
			""")
	Optional<Meeting> findDetailById(@Param("id") Long id);

	/**
	 * 자리가 있을 때만 승인 인원을 1명 올리고, 마지막 자리였으면 마감(FULL)으로 바꾼다. 0이면 정원이 찼다. 정원 제한이 없으면(NULL) 늘
	 * 올리고 마감하지 않는다. 이미 읽어 둔 모임 엔티티의 승인 인원과 상태는 바뀌지 않는다.
	 * <p>
	 * MySQL은 대입을 왼쪽부터 차례로 계산하므로, 올리기 전 인원으로 판단하는 status를 먼저 쓴다. 순서를 지키려고 네이티브 쿼리를 쓴다.
	 */
	@Modifying(flushAutomatically = true)
	@NativeQuery("""
			update meeting
			set status = if(approved_count + 1 >= capacity, 'FULL', status),
			    approved_count = approved_count + 1
			where id = :id and (capacity is null or approved_count < capacity)
			""")
	int takeSeat(@Param("id") long id);

	/**
	 * 참가를 취소한 사람의 자리를 비운다. 승인 인원을 1명 내리고, 마감(FULL)이었으면 다시 모집중으로 바꾼다. 방장 자리는 비우지 않는다(0을
	 * 돌려준다). {@link #takeSeat}처럼 이미 읽어 둔 모임 엔티티의 값은 바뀌지 않는다
	 */
	@Modifying(flushAutomatically = true)
	@NativeQuery("""
			update meeting
			set status = if(status = 'FULL', 'RECRUITING', status),
			    approved_count = approved_count - 1
			where id = :id and approved_count > 1
			""")
	int releaseSeat(@Param("id") long id);

	/**
	 * 참가자의 동의를 얻은 모집중·마감 모임을 취소한다. 부르는 쪽이 모임을 잠그고 부른다. {@link #releaseSeat}과 같은 트랜잭션에서
	 * 쓰이므로 엔티티로 바꾸지 않는다. 엔티티를 저장하면 비운 자리가 옛 값으로 돌아간다. JPQL은 {@code @UpdateTimestamp}를 채우지
	 * 않아 수정 시각도 함께 넣는다
	 */
	@Modifying(flushAutomatically = true)
	@Query("""
			update Meeting m
			set m.status = com.mapmeet.api.domain.meeting.domain.MeetingStatus.CANCELED,
			    m.cancelType = com.mapmeet.api.domain.meeting.domain.CancelType.AGREED,
			    m.canceledAt = :now, m.updatedAt = :now
			where m.id = :id
			  and m.status in (com.mapmeet.api.domain.meeting.domain.MeetingStatus.RECRUITING,
			                   com.mapmeet.api.domain.meeting.domain.MeetingStatus.FULL)
			""")
	int cancelByAgreement(@Param("id") long id, @Param("now") LocalDateTime now);

	/** 같은 개설 요청 키로 이미 만든 모임 (uk_meeting_host_create_request_key) */
	@Query("select m from Meeting m where m.host.id = :hostId and m.createRequestKey = :key")
	Optional<Meeting> findByCreateRequestKey(@Param("hostId") Long hostId, @Param("key") String key);

}
