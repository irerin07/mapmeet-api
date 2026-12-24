package com.mapmeet.api.domain.meeting.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import com.mapmeet.api.domain.meeting.domain.DistrictCategoryCountRow;
import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.meeting.domain.PlaceMeetingRow;
import com.mapmeet.api.domain.meeting.domain.PlacePinRow;
import com.mapmeet.api.domain.meeting.domain.ProvincePinRow;
import com.mapmeet.api.domain.meeting.domain.RegionPinRow;
import com.mapmeet.api.domain.place.domain.MapArea;
import com.mapmeet.api.global.paging.PagedResult;
import com.mapmeet.api.global.paging.Paging;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MeetingRepository extends JpaRepository<Meeting, Long> {

	/**
	 * 지도·장소 목록에 보이는 모임 (별칭 m, 파라미터 :now, :applicableOnly). 취소·종료된 모임과 체크인 마감 시각이 된 모임은 항상
	 * 숨긴다. 신청 가능만 보기(:applicableOnly)면 모집중이면서 신청 마감 전인 모임만 남긴다. 텍스트 블록은 이어 붙이는 쪽의 끝 공백을
	 * 지우므로 괄호로 감싸 {@code and(...)}로 붙게 한다
	 */
	String VISIBLE_MEETING = """
			(m.status in ('RECRUITING', 'FULL')
			  and m.checkin_end_at > :now
			  and (not :applicableOnly or (m.status = 'RECRUITING' and m.cancel_deadline_at > :now)))
			""";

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
		return findPlacePins(area.toPolygonWkt(), now, applicableOnly);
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
			  and """ + VISIBLE_MEETING + """
			group by p.id
			""")
	List<PlacePinRow> findPlacePins(@Param("envelope") String envelope, @Param("now") LocalDateTime now,
			@Param("applicableOnly") boolean applicableOnly);

	/**
	 * 축소한 지도의 시군구 묶음: 시군구마다 보이는 모임 수와 고정된 대표 위치. 대표 위치가 없는 시군구(경계 자료가 아직 없는 새 구)는 보이는 모임이
	 * 있는 장소들의 평균 위치. 전국 시군구가 256개라 영역으로 자르지 않고 모두 준다. 시군구 코드가 없거나 시군구 표에 없는(폐지된 옛 코드) 장소는
	 * 빠진다
	 */
	@Query(nativeQuery = true, value = """
			select d.code as districtCode, d.province_name as provinceName, d.name as name,
			       coalesce(d.latitude, round(avg(v.latitude), 7)) as latitude,
			       coalesce(d.longitude, round(avg(v.longitude), 7)) as longitude,
			       sum(v.meeting_count) as meetingCount
			from (
			    select p.district_code,
			           ST_Latitude(p.location) as latitude, ST_Longitude(p.location) as longitude,
			           count(*) as meeting_count
			    from place p
			    join meeting m on m.place_id = p.id
			    where p.active
			      and p.district_code is not null
			      and""" + VISIBLE_MEETING + """
			    group by p.id
			) v
			join district d on d.code = v.district_code
			group by d.code
			""")
	List<RegionPinRow> findRegionPins(@Param("now") LocalDateTime now, @Param("applicableOnly") boolean applicableOnly);

	/**
	 * 넓게 축소한 지도의 시도 묶음: 시도마다 보이는 모임 수와 고정된 대표 위치. 시군구 표를 거쳐 이어서, 시군구 묶음에서 빠지는 장소(코드가 없거나
	 * 폐지된 옛 코드)는 여기서도 빠지고 두 묶음의 합계가 같다
	 */
	@Query(nativeQuery = true, value = """
			select v.code as provinceCode, v.name as name, v.short_name as shortName,
			       v.latitude as latitude, v.longitude as longitude, count(*) as meetingCount
			from meeting m
			join place p on p.id = m.place_id
			join district d on d.code = p.district_code
			join province v on v.code = left(d.code, 2)
			where p.active
			  and """ + VISIBLE_MEETING + """
			group by v.code
			""")
	List<ProvincePinRow> findProvincePins(@Param("now") LocalDateTime now,
			@Param("applicableOnly") boolean applicableOnly);

	/**
	 * 비회원에게 보여 줄 시군구·카테고리별 보이는 모임 수. 시군구 코드 순, 그 안에서 카테고리 정렬 순서. 시군구 묶음에서 빠지는 장소(코드가 없거나
	 * 폐지된 옛 코드)는 여기서도 빠진다. 비회원에게 장소가 드러나지 않게 위치는 읽지 않는다
	 */
	@Query(nativeQuery = true, value = """
			select d.code as districtCode, d.province_name as provinceName, d.name as districtName,
			       c.code as categoryCode, c.name as categoryName, count(*) as meetingCount
			from meeting m
			join place p on p.id = m.place_id
			join district d on d.code = p.district_code
			join category c on c.id = m.category_id
			where p.active
			  and """ + VISIBLE_MEETING + """
			group by d.code, c.id
			order by d.code, c.sort_order, c.id
			""")
	List<DistrictCategoryCountRow> countByDistrictAndCategory(@Param("now") LocalDateTime now,
			@Param("applicableOnly") boolean applicableOnly);

	/** 핀을 눌렀을 때 그 장소의 보이는 모임. 집합 시각 순, count 없이 다음 페이지 여부만 안다 */
	default PagedResult<PlaceMeetingRow> findPlaceMeetings(long placeId, LocalDateTime now, boolean applicableOnly,
			int page, int size) {
		List<PlaceMeetingRow> rows = findPlaceMeetings(placeId, now, applicableOnly, Paging.offset(page, size),
				Paging.fetchSize(size));

		return PagedResult.fromFetched(rows, page, size);
	}

	@Query(nativeQuery = true, value = """
			select m.id as id, m.title as title, c.code as categoryCode, c.name as categoryName,
			       m.meet_at as meetAt, m.capacity as capacity, m.approved_count as approvedCount,
			       m.status as status, m.cancel_deadline_at as cancelDeadlineAt
			from meeting m
			join category c on c.id = m.category_id
			where m.place_id = :placeId
			  and """ + VISIBLE_MEETING + """
			order by m.meet_at, m.id
			limit :limit offset :offset
			""")
	List<PlaceMeetingRow> findPlaceMeetings(@Param("placeId") long placeId, @Param("now") LocalDateTime now,
			@Param("applicableOnly") boolean applicableOnly, @Param("offset") long offset, @Param("limit") int limit);

	/** 상세 화면용. 방장·장소·카테고리를 함께 읽는다 (open-in-view를 끄므로 트랜잭션 밖에서 지연 로딩할 수 없다) */
	@Query("""
			select m from Meeting m
			join fetch m.host
			join fetch m.place
			join fetch m.category
			where m.id = :id
			""")
	Optional<Meeting> findDetailById(@Param("id") Long id);

	/** 같은 개설 요청 키로 이미 만든 모임의 ID (uk_meeting_host_create_request_key) */
	@Query("select m.id from Meeting m where m.host.id = :hostId and m.createRequestKey = :key")
	Optional<Long> findIdByCreateRequestKey(@Param("hostId") Long hostId, @Param("key") String key);

}
