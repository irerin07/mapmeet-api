package com.mapmeet.api.domain.meeting.repository;

import java.util.Set;

import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.meeting.domain.MeetingFilter;
import com.mapmeet.api.domain.meeting.domain.PlacePinRow;
import com.mapmeet.api.domain.place.domain.MapArea;
import com.mapmeet.api.domain.place.domain.Place;
import com.mapmeet.api.support.RepositoryTestSupport;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 카테고리·날짜 필터. 모든 지도·목록 쿼리가 같은 조건(MeetingConditions)을 쓰므로 경계값은 지도 핀으로 검사하고, 나머지는 그 조건을
 * 따르는지만 본다.
 */
class MeetingFilterQueryTest extends RepositoryTestSupport {

	/** 서울시청 주변 */
	private static final MapArea CITY_HALL = new MapArea(37.55, 126.96, 37.58, 126.99);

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

	private Meeting meeting(Place place, String categoryCode) {
		return fixtures.meeting(fixtures.member(), (m) -> m.place(place).category(fixtures.category(categoryCode)));
	}

	private Long categoryId(String code) {
		return fixtures.category(code).getId();
	}

}
