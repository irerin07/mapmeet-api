package com.mapmeet.api.domain.meeting.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import com.mapmeet.api.domain.meeting.domain.MapArea;
import com.mapmeet.api.domain.meeting.domain.Meeting;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MeetingRepository extends JpaRepository<Meeting, Long> {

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

	/** 지도 핀: 영역 안 장소마다 보이는 모임 수 */
	default List<PlacePinRow> findPlacePins(MapArea area, LocalDateTime now, boolean applicableOnly) {
		return findPlacePins(envelope(area), now, applicableOnly);
	}

	/**
	 * SPATIAL 인덱스를 타도록 MBRContains로 영역을 거른다 (ST_Distance_Sphere 같은 함수는 인덱스를 쓰지 않는다). 좌표는
	 * MySQL이 126.98000000000002처럼 오차를 붙여 돌려주므로 소수 7자리(약 1cm)로 반올림한다
	 */
	@Query(nativeQuery = true, value = """
			select p.id as placeId, p.name as name,
			       round(ST_Latitude(p.location), 7) as latitude, round(ST_Longitude(p.location), 7) as longitude,
			       count(*) as meetingCount
			from place p
			join meeting m on m.place_id = p.id
			where MBRContains(ST_GeomFromText(:envelope, 4326), p.location)
			  and p.active
			  and m.status in ('RECRUITING', 'FULL')
			  and m.checkin_end_at > :now
			  and (not :applicableOnly or (m.status = 'RECRUITING' and m.cancel_deadline_at > :now))
			group by p.id
			""")
	List<PlacePinRow> findPlacePins(@Param("envelope") String envelope, @Param("now") LocalDateTime now,
			@Param("applicableOnly") boolean applicableOnly);

	/** 영역을 SRID 4326 다각형 WKT로. 4326은 위도·경도 순서다 */
	private static String envelope(MapArea area) {
		return "POLYGON((%s %s, %s %s, %s %s, %s %s, %s %s))".formatted(area.swLat(), area.swLng(), area.neLat(),
				area.swLng(), area.neLat(), area.neLng(), area.swLat(), area.neLng(), area.swLat(), area.swLng());
	}

	/** 같은 개설 요청 키로 이미 만든 모임의 ID (uk_meeting_host_create_request_key) */
	@Query("select m.id from Meeting m where m.host.id = :hostId and m.createRequestKey = :key")
	Optional<Long> findIdByCreateRequestKey(@Param("hostId") Long hostId, @Param("key") String key);

}
