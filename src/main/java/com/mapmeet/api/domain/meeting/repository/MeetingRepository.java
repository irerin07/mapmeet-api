package com.mapmeet.api.domain.meeting.repository;

import java.time.LocalDateTime;
import java.util.Optional;

import com.mapmeet.api.domain.meeting.domain.Meeting;
import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MeetingRepository extends JpaRepository<Meeting, Long>, MeetingMapRepository {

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
	 * 모임 행을 잠그고 가장 최근에 커밋된 값을 읽는다 (SELECT ... FOR UPDATE). 엔티티를 고치면 모든 컬럼을 저장하므로, 잠그지 않으면
	 * 그 사이 승인으로 올라간 승인 인원을 옛 값으로 덮어쓴다. 회원 행도 잠그면 회원 → 모임 순으로 잠근다
	 */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select m from Meeting m where m.id = :id")
	Optional<Meeting> findByIdForUpdate(@Param("id") Long id);

	/** 같은 개설 요청 키로 이미 만든 모임의 ID (uk_meeting_host_create_request_key) */
	@Query("select m.id from Meeting m where m.host.id = :hostId and m.createRequestKey = :key")
	Optional<Long> findIdByCreateRequestKey(@Param("hostId") Long hostId, @Param("key") String key);

}
