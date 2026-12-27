package com.mapmeet.api.domain.meeting.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.meeting.domain.RegionPinRow;
import com.mapmeet.api.domain.place.domain.Place;
import com.mapmeet.api.support.RepositoryTestSupport;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;

/**
 * 축소한 지도의 시군구 묶음: 시군구마다 이름, 보이는 모임 수, 고정된 대표 위치(없으면 모임이 있는 장소들의 평균 위치). 보이는 모임의 조건(경계값)은
 * 지도 핀과 같은 SQL 조건이라 MeetingMapQueryTest에서 검사하고, 여기서는 묶음이 그 조건을 따르는지 본다.
 */
class RegionMeetingQueryTest extends RepositoryTestSupport {

	private static final String JUNG_GU = "11140";

	private static final String JONGNO_GU = "11110";

	/** 2026년 개편으로 새로 생겨 공식 경계 자료가 아직 없는 구 (대표 위치 없음) */
	private static final String SEOHAE_GU = "28275";

	@Autowired
	MeetingRepository meetingRepository;

	@Test
	void 시군구마다_이름과_모임_수와_고정된_대표_위치를_준다() {
		Place cityHall = fixtures.place(37.5665, 126.9780, JUNG_GU);
		Place euljiro = fixtures.place(37.5645, 126.9800, JUNG_GU);
		Place gwanghwamun = fixtures.place(37.5760, 126.9769, JONGNO_GU);
		fixtures.meeting(fixtures.member(), (m) -> m.place(cityHall));
		fixtures.meeting(fixtures.member(), (m) -> m.place(cityHall));
		fixtures.meeting(fixtures.member(), (m) -> m.place(euljiro));
		fixtures.meeting(fixtures.member(), (m) -> m.place(gwanghwamun));

		assertThat(this.meetingRepository.findRegionPins(clock.now(), false))
			.extracting(RegionPinRow::getDistrictCode, RegionPinRow::getProvinceName, RegionPinRow::getName,
					RegionPinRow::getLatitude, RegionPinRow::getLongitude, RegionPinRow::getMeetingCount)
			.containsExactlyInAnyOrder(tuple(JUNG_GU, "서울특별시", "중구", 37.5601444, 126.9959719, 3L),
					tuple(JONGNO_GU, "서울특별시", "종로구", 37.5949098, 126.9773538, 1L));
	}

	@Test
	void 대표_위치가_없는_시군구는_보이는_모임이_있는_장소들의_평균_위치를_준다() {
		Place first = fixtures.place(37.5500, 126.6700, SEOHAE_GU);
		Place second = fixtures.place(37.5400, 126.6800, SEOHAE_GU);
		fixtures.meeting(fixtures.member(), (m) -> m.place(first));
		fixtures.meeting(fixtures.member(), (m) -> m.place(second));

		assertThat(this.meetingRepository.findRegionPins(clock.now(), false))
			.extracting(RegionPinRow::getDistrictCode, RegionPinRow::getLatitude, RegionPinRow::getLongitude)
			.containsExactly(tuple(SEOHAE_GU, 37.545, 126.675));
	}

	@Test
	void 시군구_코드가_없거나_현존하지_않는_코드인_장소는_빠진다() {
		fixtures.meeting(fixtures.member(), (m) -> m.place(fixtures.place(37.5665, 126.9780, null)));
		fixtures.meeting(fixtures.member(), (m) -> m.place(fixtures.place(35.1460, 126.9230, "29110")));

		assertThat(this.meetingRepository.findRegionPins(clock.now(), false)).isEmpty();
	}

	@Test
	void 대표_위치가_없을_때_보이지_않는_모임의_장소는_평균_위치에_넣지_않는다() {
		Place visible = fixtures.place(37.5500, 126.6700, SEOHAE_GU);
		Place canceledOnly = fixtures.place(37.6000, 126.7000, SEOHAE_GU);
		fixtures.meeting(fixtures.member(), (m) -> m.place(visible));
		Meeting canceled = fixtures.meeting(fixtures.member(), (m) -> m.place(canceledOnly));
		em.createNativeQuery(
				"update meeting set status = 'CANCELED', cancel_type = 'NO_PARTICIPANTS', canceled_at = :now where id = :id")
			.setParameter("now", clock.now())
			.setParameter("id", canceled.getId())
			.executeUpdate();

		assertThat(this.meetingRepository.findRegionPins(clock.now(), false))
			.extracting(RegionPinRow::getLatitude, RegionPinRow::getLongitude, RegionPinRow::getMeetingCount)
			.containsExactly(tuple(37.55, 126.67, 1L));
	}

	@Test
	void 신청_가능만이면_정원이_찬_모임은_세지_않는다() {
		Place place = fixtures.place(37.5665, 126.9780, JUNG_GU);
		Meeting full = fixtures.meeting(fixtures.member(), (m) -> m.place(place));
		fixtures.meeting(fixtures.member(), (m) -> m.place(place));
		em.createNativeQuery("update meeting set status = 'FULL' where id = :id")
			.setParameter("id", full.getId())
			.executeUpdate();

		assertThat(this.meetingRepository.findRegionPins(clock.now(), true)).extracting(RegionPinRow::getMeetingCount)
			.containsExactly(1L);
	}

	@Test
	void 숨긴_장소는_빠진다() {
		Place hidden = fixtures.place(37.5665, 126.9780, JUNG_GU);
		fixtures.meeting(fixtures.member(), (m) -> m.place(hidden));
		em.createNativeQuery("update place set active = false where id = :id")
			.setParameter("id", hidden.getId())
			.executeUpdate();

		assertThat(this.meetingRepository.findRegionPins(clock.now(), false)).isEmpty();
	}

}
