package com.mapmeet.api.domain.meeting.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.meeting.domain.ProvincePinRow;
import com.mapmeet.api.domain.place.domain.Place;
import com.mapmeet.api.support.RepositoryTestSupport;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;

/**
 * 넓게 축소한 지도의 시도 묶음: 시도마다 이름, 보이는 모임 수, 고정된 대표 위치. 보이는 모임의 조건(경계값)은 지도 핀과 같은 SQL 조건이라
 * MeetingMapQueryTest에서 검사하고, 여기서는 묶음이 그 조건을 따르는지 본다.
 */
class ProvinceMeetingQueryTest extends RepositoryTestSupport {

	private static final String JUNG_GU = "11140";

	private static final String JONGNO_GU = "11110";

	private static final String CHUNCHEON = "51110";

	/** 구가 있는 시의 시 코드. 앞 2자리(경기)는 시도 표에 있지만 시군구 표에는 없다 */
	private static final String SUWON_CITY = "41110";

	@Autowired
	MeetingRepository meetingRepository;

	@Test
	void 시도마다_이름과_모임_수와_고정된_대표_위치를_준다() {
		Place cityHall = fixtures.place(37.5665, 126.9780, JUNG_GU);
		Place gwanghwamun = fixtures.place(37.5760, 126.9769, JONGNO_GU);
		Place chuncheon = fixtures.place(37.8813, 127.7300, CHUNCHEON);
		fixtures.meeting(fixtures.member(), (m) -> m.place(cityHall));
		fixtures.meeting(fixtures.member(), (m) -> m.place(cityHall));
		fixtures.meeting(fixtures.member(), (m) -> m.place(gwanghwamun));
		fixtures.meeting(fixtures.member(), (m) -> m.place(chuncheon));

		assertThat(this.meetingRepository.findProvincePins(clock.now(), false))
			.extracting(ProvincePinRow::getProvinceCode, ProvincePinRow::getName, ProvincePinRow::getShortName,
					ProvincePinRow::getLatitude, ProvincePinRow::getLongitude, ProvincePinRow::getMeetingCount)
			.containsExactlyInAnyOrder(tuple("11", "서울특별시", "서울", latitude("11"), longitude("11"), 3L),
					tuple("51", "강원특별자치도", "강원", latitude("51"), longitude("51"), 1L));
	}

	@Test
	void 신청_가능만이면_정원이_찬_모임은_세지_않는다() {
		Place place = fixtures.place(37.5665, 126.9780, JUNG_GU);
		Meeting full = fixtures.meeting(fixtures.member(), (m) -> m.place(place));
		fixtures.meeting(fixtures.member(), (m) -> m.place(place));
		em.createNativeQuery("update meeting set status = 'FULL' where id = :id")
			.setParameter("id", full.getId())
			.executeUpdate();

		assertThat(this.meetingRepository.findProvincePins(clock.now(), true))
			.extracting(ProvincePinRow::getMeetingCount)
			.containsExactly(1L);
	}

	@Test
	void 숨긴_장소는_빠진다() {
		Place hidden = fixtures.place(37.5665, 126.9780, JUNG_GU);
		fixtures.meeting(fixtures.member(), (m) -> m.place(hidden));
		em.createNativeQuery("update place set active = false where id = :id")
			.setParameter("id", hidden.getId())
			.executeUpdate();

		assertThat(this.meetingRepository.findProvincePins(clock.now(), false)).isEmpty();
	}

	@Test
	void 시군구_표에_없는_코드의_장소는_시군구_묶음처럼_시도에서도_빠진다() {
		Place suwonCity = fixtures.place(37.2636, 127.0286, SUWON_CITY);
		Place unknown = fixtures.place(37.5665, 126.9780, null);
		fixtures.meeting(fixtures.member(), (m) -> m.place(suwonCity));
		fixtures.meeting(fixtures.member(), (m) -> m.place(unknown));

		assertThat(this.meetingRepository.findRegionPins(clock.now(), false)).isEmpty();
		assertThat(this.meetingRepository.findProvincePins(clock.now(), false)).isEmpty();
	}

	private Double latitude(String provinceCode) {
		return position("latitude", provinceCode);
	}

	private Double longitude(String provinceCode) {
		return position("longitude", provinceCode);
	}

	private Double position(String column, String provinceCode) {
		return (Double) em.createNativeQuery("select " + column + " from province where code = :code")
			.setParameter("code", provinceCode)
			.getSingleResult();
	}

}
