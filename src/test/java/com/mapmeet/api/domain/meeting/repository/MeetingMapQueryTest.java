package com.mapmeet.api.domain.meeting.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import java.util.List;

import com.mapmeet.api.domain.meeting.domain.MapArea;
import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.meeting.domain.PlacePinRow;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.domain.place.domain.Place;
import com.mapmeet.api.support.RepositoryTestSupport;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;

/**
 * 지도 핀: 영역 안 장소마다 보이는 모임 수. 항상 숨기는 것은 취소·종료된 모임, 체크인 마감 시각이 된 모임, 숨긴 장소(active = false)의
 * 모임이다.
 */
class MeetingMapQueryTest extends RepositoryTestSupport {

	/** 서울시청 주변 */
	private static final MapArea CITY_HALL = new MapArea(37.55, 126.96, 37.58, 126.99);

	@Autowired
	MeetingRepository meetingRepository;

	@Test
	void 영역_안_장소마다_모임_수와_위치를_준다() {
		Member host = fixtures.member();
		Place twoMeetings = fixtures.place(37.5665, 126.9780);
		Place oneMeeting = fixtures.place(37.5700, 126.9800);
		fixtures.meeting(host, (m) -> m.place(twoMeetings));
		fixtures.meeting(fixtures.member(), (m) -> m.place(twoMeetings));
		fixtures.meeting(fixtures.member(), (m) -> m.place(oneMeeting));

		List<PlacePinRow> pins = this.meetingRepository.findPlacePins(CITY_HALL, clock.now(), false);

		assertThat(pins)
			.extracting(PlacePinRow::getPlaceId, PlacePinRow::getName, PlacePinRow::getLatitude,
					PlacePinRow::getLongitude, PlacePinRow::getMeetingCount)
			.containsExactlyInAnyOrder(tuple(twoMeetings.getId(), twoMeetings.getName(), 37.5665, 126.9780, 2L),
					tuple(oneMeeting.getId(), oneMeeting.getName(), 37.5700, 126.9800, 1L));
	}

	@Test
	void 영역_밖_장소는_빠진다() {
		Member host = fixtures.member();
		Place north = fixtures.place(37.5801, 126.9780);
		Place east = fixtures.place(37.5665, 126.9901);
		fixtures.meeting(host, (m) -> m.place(north));
		fixtures.meeting(fixtures.member(), (m) -> m.place(east));

		assertThat(this.meetingRepository.findPlacePins(CITY_HALL, clock.now(), false)).isEmpty();
	}

	@Test
	void 취소되거나_종료된_모임은_세지_않는다() {
		Place place = fixtures.place(37.5665, 126.9780);
		Meeting ended = fixtures.meeting(fixtures.member(), (m) -> m.place(place));
		Meeting canceled = fixtures.meeting(fixtures.member(), (m) -> m.place(place));
		fixtures.meeting(fixtures.member(), (m) -> m.place(place));
		em.createNativeQuery("update meeting set status = 'ENDED', ended_at = :now where id = :id")
			.setParameter("now", clock.now())
			.setParameter("id", ended.getId())
			.executeUpdate();
		em.createNativeQuery(
				"update meeting set status = 'CANCELED', cancel_type = 'NO_PARTICIPANTS', canceled_at = :now where id = :id")
			.setParameter("now", clock.now())
			.setParameter("id", canceled.getId())
			.executeUpdate();

		assertThat(this.meetingRepository.findPlacePins(CITY_HALL, clock.now(), false))
			.extracting(PlacePinRow::getMeetingCount)
			.containsExactly(1L);
	}

	@Test
	void 체크인_마감_1분_전_모임은_센다() {
		Meeting meeting = fixtures.meeting(fixtures.member(), (m) -> m.place(fixtures.place(37.5665, 126.9780)));

		assertThat(this.meetingRepository.findPlacePins(CITY_HALL, meeting.getCheckinEndAt().minusMinutes(1), false))
			.extracting(PlacePinRow::getMeetingCount)
			.containsExactly(1L);
	}

	@Test
	void 체크인_마감_시각이_된_모임은_세지_않는다() {
		Meeting meeting = fixtures.meeting(fixtures.member(), (m) -> m.place(fixtures.place(37.5665, 126.9780)));

		assertThat(this.meetingRepository.findPlacePins(CITY_HALL, meeting.getCheckinEndAt(), false)).isEmpty();
	}

	@Test
	void 신청_가능만이면_정원이_찬_모임은_세지_않는다() {
		Place place = fixtures.place(37.5665, 126.9780);
		Meeting full = fixtures.meeting(fixtures.member(), (m) -> m.place(place));
		fixtures.meeting(fixtures.member(), (m) -> m.place(place));
		em.createNativeQuery("update meeting set status = 'FULL' where id = :id")
			.setParameter("id", full.getId())
			.executeUpdate();

		assertThat(this.meetingRepository.findPlacePins(CITY_HALL, clock.now(), true))
			.extracting(PlacePinRow::getMeetingCount)
			.containsExactly(1L);
		assertThat(this.meetingRepository.findPlacePins(CITY_HALL, clock.now(), false))
			.extracting(PlacePinRow::getMeetingCount)
			.containsExactly(2L);
	}

	@Test
	void 신청_가능만이면_신청_마감_1분_전_모임은_센다() {
		Meeting meeting = fixtures.meeting(fixtures.member(), (m) -> m.place(fixtures.place(37.5665, 126.9780)));

		assertThat(this.meetingRepository.findPlacePins(CITY_HALL, meeting.getCancelDeadlineAt().minusMinutes(1), true))
			.extracting(PlacePinRow::getMeetingCount)
			.containsExactly(1L);
	}

	@Test
	void 신청_가능만이면_신청_마감_시각이_된_모임은_세지_않고_끄면_센다() {
		Meeting meeting = fixtures.meeting(fixtures.member(), (m) -> m.place(fixtures.place(37.5665, 126.9780)));

		assertThat(this.meetingRepository.findPlacePins(CITY_HALL, meeting.getCancelDeadlineAt(), true)).isEmpty();
		assertThat(this.meetingRepository.findPlacePins(CITY_HALL, meeting.getCancelDeadlineAt(), false))
			.extracting(PlacePinRow::getMeetingCount)
			.containsExactly(1L);
	}

	@Test
	void 원본에서_사라져_숨긴_장소는_빠진다() {
		Place hidden = fixtures.place(37.5665, 126.9780);
		fixtures.meeting(fixtures.member(), (m) -> m.place(hidden));
		em.createNativeQuery("update place set active = false where id = :id")
			.setParameter("id", hidden.getId())
			.executeUpdate();

		assertThat(this.meetingRepository.findPlacePins(CITY_HALL, clock.now(), false)).isEmpty();
	}

}
