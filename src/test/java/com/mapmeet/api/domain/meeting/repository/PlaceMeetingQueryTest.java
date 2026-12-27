package com.mapmeet.api.domain.meeting.repository;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import java.util.function.Consumer;

import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.meeting.domain.PlaceMeetingRow;
import com.mapmeet.api.domain.place.domain.Place;
import com.mapmeet.api.global.paging.PagedResult;
import com.mapmeet.api.support.RepositoryTestSupport;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;

/**
 * 핀을 눌렀을 때 그 장소의 모임 목록. 보이는 모임의 조건(경계값)은 지도 핀과 같은 SQL 조건을 쓰므로
 * {@code MeetingMapQueryTest}에서 검사하고, 여기서는 목록이 그 조건을 따르는지와 순서·페이징을 본다.
 */
class PlaceMeetingQueryTest extends RepositoryTestSupport {

	@Autowired
	MeetingRepository meetingRepository;

	@Test
	void 그_장소의_보이는_모임만_집합_시각_순으로_준다() {
		Place place = fixtures.place();
		Meeting later = meetingAt(place, 3);
		Meeting sooner = meetingAt(place, 2);
		Meeting canceled = meetingAt(place, 4);
		meetingAt(fixtures.place(), 2);
		em.createNativeQuery(
				"update meeting set status = 'CANCELED', cancel_type = 'NO_PARTICIPANTS', canceled_at = :now where id = :id")
			.setParameter("now", clock.now())
			.setParameter("id", canceled.getId())
			.executeUpdate();

		PagedResult<PlaceMeetingRow> result = this.meetingRepository.findPlaceMeetings(place.getId(), clock.now(),
				false, 1, 20);

		assertThat(result.items()).extracting(PlaceMeetingRow::getId).containsExactly(sooner.getId(), later.getId());
		assertThat(result.page().hasNext()).isFalse();
	}

	@Test
	void 목록에는_화면에_보일_값이_담긴다() {
		Place place = fixtures.place();
		Meeting meeting = meetingAt(place, 2);

		PlaceMeetingRow row = this.meetingRepository.findPlaceMeetings(place.getId(), clock.now(), false, 1, 20)
			.items()
			.getFirst();

		assertThat(row.getTitle()).isEqualTo(meeting.getTitle());
		assertThat(row.getCategoryCode()).isEqualTo("FOOD");
		assertThat(row.getCategoryName()).isEqualTo("맛집");
		assertThat(row.getMeetAt()).isEqualTo(meeting.getMeetAt());
		assertThat(row.getCapacity()).isEqualTo(4);
		assertThat(row.getApprovedCount()).isEqualTo(1);
		assertThat(row.getStatus()).isEqualTo("RECRUITING");
		assertThat(row.getCancelDeadlineAt()).isEqualTo(meeting.getCancelDeadlineAt());
	}

	@Test
	void 한_페이지보다_많으면_다음_페이지가_있다고_알린다() {
		Place place = fixtures.place();
		Meeting first = meetingAt(place, 2);
		Meeting second = meetingAt(place, 3);
		Meeting third = meetingAt(place, 4);

		PagedResult<PlaceMeetingRow> page1 = this.meetingRepository.findPlaceMeetings(place.getId(), clock.now(), false,
				1, 2);
		PagedResult<PlaceMeetingRow> page2 = this.meetingRepository.findPlaceMeetings(place.getId(), clock.now(), false,
				2, 2);

		assertThat(page1.items()).extracting(PlaceMeetingRow::getId).containsExactly(first.getId(), second.getId());
		assertThat(page1.page().hasNext()).isTrue();
		assertThat(page2.items()).extracting(PlaceMeetingRow::getId).containsExactly(third.getId());
		assertThat(page2.page().hasNext()).isFalse();
	}

	@Test
	void 신청_가능만이면_정원이_찬_모임은_빠진다() {
		Place place = fixtures.place();
		Meeting full = meetingAt(place, 2);
		Meeting recruiting = meetingAt(place, 3);
		em.createNativeQuery("update meeting set status = 'FULL' where id = :id")
			.setParameter("id", full.getId())
			.executeUpdate();

		assertThat(this.meetingRepository.findPlaceMeetings(place.getId(), clock.now(), true, 1, 20).items())
			.extracting(PlaceMeetingRow::getId)
			.containsExactly(recruiting.getId());
	}

	/** 지금부터 days일 뒤 19:00에 모이는 모임. 신청 마감·체크인 시각도 그 집합 시각에 맞춘다 */
	private Meeting meetingAt(Place place, int days) {
		LocalDateTime meetAt = clock.now().toLocalDate().plusDays(days).atTime(19, 0);
		Consumer<Meeting.MeetingBuilder> custom = (m) -> m.place(place)
			.meetAt(meetAt)
			.cancelDeadlineAt(meetAt.minusHours(2))
			.checkinStartAt(meetAt.minusMinutes(20))
			.checkinEndAt(meetAt.plusMinutes(40));

		return fixtures.meeting(fixtures.member(), custom);
	}

}
