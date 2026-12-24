package com.mapmeet.api.domain.meeting.repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Set;

import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.meeting.domain.MeetingFilter;
import com.mapmeet.api.domain.meeting.domain.PlaceMeetingRow;
import com.mapmeet.api.domain.meeting.domain.PlacePinRow;
import com.mapmeet.api.domain.meeting.domain.ProvincePinRow;
import com.mapmeet.api.domain.meeting.domain.RegionPinRow;
import com.mapmeet.api.domain.place.domain.MapArea;
import com.mapmeet.api.domain.place.domain.Place;
import com.mapmeet.api.support.RepositoryTestSupport;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

/**
 * 카테고리·날짜 필터. 모든 지도·목록 쿼리가 같은 조건(MeetingConditions)을 쓰므로 경계값은 지도 핀으로 검사하고, 나머지는 그 조건을
 * 따르는지만 본다.
 */
class MeetingFilterQueryTest extends RepositoryTestSupport {

	/** 서울시청 주변 */
	private static final MapArea CITY_HALL = new MapArea(37.55, 126.96, 37.58, 126.99);

	/** 2026년 개편으로 새로 생겨 대표 위치가 없는 구. 장소들의 평균 위치를 쓴다 */
	private static final String SEOHAE_GU = "28275";

	@Autowired
	MeetingRepository meetingRepository;

	@Test
	void 고른_카테고리들의_모임만_세고_고르지_않으면_모두_센다() {
		Place place = fixtures.place();
		meeting(place, "FOOD");
		meeting(place, "SPORTS");
		meeting(place, "TALK");
		MeetingFilter foodAndSports = MeetingFilter.builder()
			.categoryIds(Set.of(categoryId("FOOD"), categoryId("SPORTS")))
			.build();

		assertThat(this.meetingRepository.findPlacePins(CITY_HALL, clock.now(), foodAndSports))
			.extracting(PlacePinRow::getMeetingCount)
			.containsExactly(2L);
		assertThat(this.meetingRepository.findPlacePins(CITY_HALL, clock.now(), MeetingFilter.builder().build()))
			.extracting(PlacePinRow::getMeetingCount)
			.containsExactly(3L);
	}

	@Test
	void 시작일_0시부터_종료일_끝까지_모이는_모임만_센다() {
		meetingAt(LocalDateTime.of(2027, 1, 7, 23, 50));
		Place firstDay = meetingAt(LocalDateTime.of(2027, 1, 8, 0, 0));
		Place lastDay = meetingAt(LocalDateTime.of(2027, 1, 10, 23, 50));
		meetingAt(LocalDateTime.of(2027, 1, 11, 0, 0));
		MeetingFilter filter = MeetingFilter.builder()
			.from(LocalDate.of(2027, 1, 8))
			.to(LocalDate.of(2027, 1, 10))
			.build();

		assertThat(this.meetingRepository.findPlacePins(CITY_HALL, clock.now(), filter))
			.extracting(PlacePinRow::getPlaceId)
			.containsExactlyInAnyOrder(firstDay.getId(), lastDay.getId());
	}

	@Test
	void 시작일과_종료일은_한쪽만_정할_수_있다() {
		Place before = meetingAt(LocalDateTime.of(2027, 1, 7, 19, 0));
		Place after = meetingAt(LocalDateTime.of(2027, 1, 9, 19, 0));
		MeetingFilter fromOnly = MeetingFilter.builder().from(LocalDate.of(2027, 1, 8)).build();
		MeetingFilter toOnly = MeetingFilter.builder().to(LocalDate.of(2027, 1, 8)).build();

		assertThat(this.meetingRepository.findPlacePins(CITY_HALL, clock.now(), fromOnly))
			.extracting(PlacePinRow::getPlaceId)
			.containsExactly(after.getId());
		assertThat(this.meetingRepository.findPlacePins(CITY_HALL, clock.now(), toOnly))
			.extracting(PlacePinRow::getPlaceId)
			.containsExactly(before.getId());
	}

	@Test
	void 장소의_모임_목록도_필터를_따른다() {
		Place place = fixtures.place();
		Meeting food = meeting(place, "FOOD");
		meeting(place, "TALK");

		assertThat(this.meetingRepository.findPlaceMeetings(place.getId(), clock.now(), only("FOOD"), 1, 20).items())
			.extracting(PlaceMeetingRow::getId)
			.containsExactly(food.getId());
	}

	@Test
	void 시군구_묶음도_필터를_따르고_평균_위치에도_걸러진_장소를_넣지_않는다() {
		Place matched = fixtures.place(37.5500, 126.6700, SEOHAE_GU);
		Place filteredOut = fixtures.place(37.6000, 126.7000, SEOHAE_GU);
		meeting(matched, "FOOD");
		meeting(filteredOut, "TALK");

		assertThat(this.meetingRepository.findRegionPins(clock.now(), only("FOOD")))
			.extracting(RegionPinRow::getLatitude, RegionPinRow::getLongitude, RegionPinRow::getMeetingCount)
			.containsExactly(tuple(37.55, 126.67, 1L));
	}

	@Test
	void 시도_묶음도_필터를_따른다() {
		Place place = fixtures.place();
		meeting(place, "FOOD");
		meeting(place, "TALK");

		assertThat(this.meetingRepository.findProvincePins(clock.now(), only("FOOD")))
			.extracting(ProvincePinRow::getMeetingCount)
			.containsExactly(1L);
	}

	private MeetingFilter only(String categoryCode) {
		return MeetingFilter.builder().categoryIds(Set.of(categoryId(categoryCode))).build();
	}

	/** 새 장소에서 meetAt에 모이는 모임을 만들고 그 장소를 돌려준다. 신청 마감·체크인 시각도 집합 시각에 맞춘다 */
	private Place meetingAt(LocalDateTime meetAt) {
		Place place = fixtures.place();
		fixtures.meeting(fixtures.member(),
				(m) -> m.place(place)
					.meetAt(meetAt)
					.cancelDeadlineAt(meetAt.minusHours(2))
					.checkinStartAt(meetAt.minusMinutes(20))
					.checkinEndAt(meetAt.plusMinutes(40)));

		return place;
	}

	private Meeting meeting(Place place, String categoryCode) {
		return fixtures.meeting(fixtures.member(), (m) -> m.place(place).category(fixtures.category(categoryCode)));
	}

	private Long categoryId(String code) {
		return fixtures.category(code).getId();
	}

}
