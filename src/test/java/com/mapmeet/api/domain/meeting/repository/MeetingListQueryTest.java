package com.mapmeet.api.domain.meeting.repository;

import java.time.LocalDateTime;
import java.util.Set;

import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.meeting.domain.MeetingFilter;
import com.mapmeet.api.domain.meeting.domain.MeetingListRow;
import com.mapmeet.api.domain.place.domain.Place;
import com.mapmeet.api.global.paging.PagedResult;
import com.mapmeet.api.support.RepositoryTestSupport;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

/**
 * 전체 모임 목록. 보이는 모임과 필터의 경계값은 지도 핀과 같은 조건이라 MeetingMapQueryTest와 MeetingFilterQueryTest에서
 * 검사하고, 여기서는 목록이 그 조건을 따르는지와 범위·순서·페이징을 본다.
 */
class MeetingListQueryTest extends RepositoryTestSupport {

	private static final String JUNG_GU = "11140";

	private static final String CHUNCHEON = "51110";

	private static final MeetingFilter ALL = MeetingFilter.viewing(false);

	@Autowired
	MeetingRepository meetingRepository;

	@Test
	void 전국의_모임을_집합_시각_순으로_장소와_지역을_붙여_준다() {
		Place seoul = fixtures.place(37.5665, 126.9780, JUNG_GU);
		Place chuncheon = fixtures.place(37.8813, 127.7300, CHUNCHEON);
		Meeting later = meetingAt(seoul, 3);
		Meeting sooner = meetingAt(chuncheon, 2);

		assertThat(this.meetingRepository.findMeetings(clock.now(), ALL, 1, 20).items())
			.extracting((row) -> row.getMeeting().getId(), MeetingListRow::getPlaceId, MeetingListRow::getPlaceName,
					MeetingListRow::getProvinceName, MeetingListRow::getDistrictName)
			.containsExactly(tuple(sooner.getId(), chuncheon.getId(), chuncheon.getName(), "강원특별자치도", "춘천시"),
					tuple(later.getId(), seoul.getId(), seoul.getName(), "서울특별시", "중구"));
	}

	@Test
	void 시군구를_모르는_장소의_모임도_지역_이름_없이_준다() {
		Meeting noCode = meetingAt(fixtures.place(37.5665, 126.9780, null), 2);
		Meeting abolishedCode = meetingAt(fixtures.place(35.1460, 126.9230, "29110"), 3);

		assertThat(this.meetingRepository.findMeetings(clock.now(), ALL, 1, 20).items())
			.extracting((row) -> row.getMeeting().getId(), MeetingListRow::getProvinceName,
					MeetingListRow::getDistrictName)
			.containsExactly(tuple(noCode.getId(), null, null), tuple(abolishedCode.getId(), null, null));
	}

	@Test
	void 숨긴_장소와_필터에_맞지_않는_모임은_빠진다() {
		Place hidden = fixtures.place();
		meetingAt(hidden, 2);
		Meeting food = meetingAt(fixtures.place(), 3);
		fixtures.meeting(fixtures.member(), (m) -> m.category(fixtures.category("TALK")));
		em.createNativeQuery("update place set active = false where id = :id")
			.setParameter("id", hidden.getId())
			.executeUpdate();
		MeetingFilter onlyFood = MeetingFilter.builder().categoryIds(Set.of(food.getCategory().getId())).build();

		assertThat(this.meetingRepository.findMeetings(clock.now(), onlyFood, 1, 20).items())
			.extracting((row) -> row.getMeeting().getId())
			.containsExactly(food.getId());
	}

	@Test
	void 같은_시각이면_먼저_만든_모임부터_페이지로_나눠_준다() {
		Meeting first = meetingAt(fixtures.place(), 2);
		Meeting second = meetingAt(fixtures.place(), 2);
		Meeting third = meetingAt(fixtures.place(), 2);

		PagedResult<MeetingListRow> page1 = this.meetingRepository.findMeetings(clock.now(), ALL, 1, 2);
		PagedResult<MeetingListRow> page2 = this.meetingRepository.findMeetings(clock.now(), ALL, 2, 2);

		assertThat(page1.items()).extracting((row) -> row.getMeeting().getId())
			.containsExactly(first.getId(), second.getId());
		assertThat(page1.page().hasNext()).isTrue();
		assertThat(page2.items()).extracting((row) -> row.getMeeting().getId()).containsExactly(third.getId());
		assertThat(page2.page().hasNext()).isFalse();
	}

	/** 지금부터 days일 뒤 19:00에 모이는 모임. 신청 마감·체크인 시각도 그 집합 시각에 맞춘다 */
	private Meeting meetingAt(Place place, int days) {
		LocalDateTime meetAt = clock.now().toLocalDate().plusDays(days).atTime(19, 0);

		return fixtures.meeting(fixtures.member(),
				(m) -> m.place(place)
					.meetAt(meetAt)
					.cancelDeadlineAt(meetAt.minusHours(2))
					.checkinStartAt(meetAt.minusMinutes(20))
					.checkinEndAt(meetAt.plusMinutes(40)));
	}

}
