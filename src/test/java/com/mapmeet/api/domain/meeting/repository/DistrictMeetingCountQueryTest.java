package com.mapmeet.api.domain.meeting.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import com.mapmeet.api.domain.meeting.domain.DistrictCategoryCountRow;
import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.place.domain.Place;
import com.mapmeet.api.support.RepositoryTestSupport;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;

/**
 * 비회원에게 보여 줄 시군구·카테고리별 모임 수. 보이는 모임의 조건(경계값)은 지도 핀과 같은 SQL 조건이라 MeetingMapQueryTest에서
 * 검사하고, 여기서는 그 조건을 따르는지만 본다.
 */
class DistrictMeetingCountQueryTest extends RepositoryTestSupport {

	private static final String JUNG_GU = "11140";

	private static final String JONGNO_GU = "11110";

	@Autowired
	MeetingRepository meetingRepository;

	@Test
	void 시군구마다_카테고리별로_신청_가능한_모임_수를_센다() {
		Place cityHall = fixtures.place(37.5665, 126.9780, JUNG_GU);
		Place euljiro = fixtures.place(37.5645, 126.9800, JUNG_GU);
		Place gwanghwamun = fixtures.place(37.5760, 126.9769, JONGNO_GU);
		meeting(cityHall, "SPORTS");
		meeting(cityHall, "FOOD");
		meeting(euljiro, "FOOD");
		meeting(gwanghwamun, "TALK");
		Meeting full = meeting(cityHall, "FOOD");
		em.createNativeQuery("update meeting set status = 'FULL' where id = :id")
			.setParameter("id", full.getId())
			.executeUpdate();

		assertThat(this.meetingRepository.countByDistrictAndCategory(clock.now(), true))
			.extracting(DistrictCategoryCountRow::getDistrictCode, DistrictCategoryCountRow::getProvinceName,
					DistrictCategoryCountRow::getDistrictName, DistrictCategoryCountRow::getCategoryCode,
					DistrictCategoryCountRow::getCategoryName, DistrictCategoryCountRow::getMeetingCount)
			.containsExactly(tuple(JONGNO_GU, "서울특별시", "종로구", "TALK", "대화", 1L),
					tuple(JUNG_GU, "서울특별시", "중구", "FOOD", "맛집", 2L), tuple(JUNG_GU, "서울특별시", "중구", "SPORTS", "운동", 1L));
	}

	@Test
	void 숨긴_장소의_모임은_세지_않는다() {
		Place hidden = fixtures.place(37.5665, 126.9780, JUNG_GU);
		meeting(hidden, "FOOD");
		em.createNativeQuery("update place set active = false where id = :id")
			.setParameter("id", hidden.getId())
			.executeUpdate();

		assertThat(this.meetingRepository.countByDistrictAndCategory(clock.now(), true)).isEmpty();
	}

	@Test
	void 시군구_코드가_없거나_현존하지_않는_코드인_장소는_빠진다() {
		meeting(fixtures.place(37.5665, 126.9780, null), "FOOD");
		meeting(fixtures.place(35.1460, 126.9230, "29110"), "FOOD");

		assertThat(this.meetingRepository.countByDistrictAndCategory(clock.now(), true)).isEmpty();
	}

	@Test
	void 카테고리는_정렬_순서대로_준다() {
		Place place = fixtures.place(37.5665, 126.9780, JUNG_GU);
		meeting(place, "FOOD");
		meeting(place, "SPORTS");
		em.createNativeQuery("update category set sort_order = 100 where code = 'FOOD'").executeUpdate();

		assertThat(this.meetingRepository.countByDistrictAndCategory(clock.now(), true))
			.extracting(DistrictCategoryCountRow::getCategoryCode)
			.containsExactly("SPORTS", "FOOD");
	}

	private Meeting meeting(Place place, String categoryCode) {
		return fixtures.meeting(fixtures.member(), (m) -> m.place(place).category(fixtures.category(categoryCode)));
	}

}
