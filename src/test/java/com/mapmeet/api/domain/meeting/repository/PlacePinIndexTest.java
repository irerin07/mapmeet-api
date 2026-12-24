package com.mapmeet.api.domain.meeting.repository;

import java.util.List;

import com.mapmeet.api.domain.meeting.domain.PlacePinRow;
import com.mapmeet.api.domain.place.domain.MapArea;
import com.mapmeet.api.support.RepositoryTestSupport;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 지도 핀 조회가 SPATIAL 인덱스를 타는지. Hibernate가 조건을 {@code MBRContains(...) = 1}로 내보내면 결과는 같지만
 * 인덱스를 못 타고 모든 장소를 훑는다. 결과만 보는 테스트로는 알 수 없어 이 연결이 읽은 행 수를 센다.
 */
class PlacePinIndexTest extends RepositoryTestSupport {

	private static final int FAR_PLACES = 3000;

	private static final MapArea CITY_HALL = new MapArea(37.55, 126.96, 37.58, 126.99);

	@Autowired
	MeetingRepository meetingRepository;

	@Test
	void 지도_핀_조회는_영역_밖_장소를_훑지_않는다() {
		Long hostId = fixtures.meeting(fixtures.member()).getHost().getId();
		insertFarPlacesWithMeeting(hostId);
		long readBefore = rowsRead();

		List<PlacePinRow> pins = this.meetingRepository.findPlacePins(CITY_HALL, clock.now(), false);

		assertThat(pins).hasSize(1);
		assertThat(rowsRead() - readBefore).isLessThan(FAR_PLACES / 10);
	}

	/** 부산 근처에 장소를 많이 만들고 장소마다 모임을 하나씩 둔다 */
	private void insertFarPlacesWithMeeting(Long hostId) {
		em.createNativeQuery("set session cte_max_recursion_depth = " + FAR_PLACES).executeUpdate();
		em.createNativeQuery("""
				insert into place (source, source_id, name, location, data_version)
				with recursive seq as (select 1 as n union all select n + 1 from seq where n < :count)
				select 'SANGGA', concat('FAR-', n), concat('먼 장소 ', n),
				       ST_SRID(POINT(129 + n / 10000, 35 + n / 10000), 4326), 'FAR'
				from seq
				""").setParameter("count", FAR_PLACES).executeUpdate();
		em.createNativeQuery("""
				insert into meeting (host_id, place_id, category_id, title, description, meet_at, capacity, join_type,
				                     cancel_deadline_at, checkin_start_at, checkin_end_at, status)
				select :hostId, p.id, c.id, '먼 모임', '설명', '2027-01-06 19:00:00', 4, 'APPROVAL',
				       '2027-01-06 17:00:00', '2027-01-06 18:40:00', '2027-01-06 19:40:00', 'RECRUITING'
				from place p
				join category c on c.code = 'FOOD'
				where p.data_version = 'FAR'
				""").setParameter("hostId", hostId).executeUpdate();
	}

	/** 이 연결이 지금까지 읽은 행 수 (MySQL의 Handler_read_% 합계) */
	private long rowsRead() {
		return em.createNativeQuery("show session status like 'Handler_read%'", Object[].class)
			.getResultList()
			.stream()
			.mapToLong((row) -> Long.parseLong(((Object[]) row)[1].toString()))
			.sum();
	}

}
