package com.mapmeet.api.domain.meeting.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.meeting.domain.MeetingStatus;
import com.mapmeet.api.support.RepositoryTestSupport;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;

/** 승인 인원은 조건부 UPDATE로만 올리고 내린다. 자리가 없으면 한 행도 바꾸지 않는다. 승인 인원은 방장을 포함한다 */
class MeetingSeatTest extends RepositoryTestSupport {

	@Autowired
	MeetingRepository meetingRepository;

	@Test
	void 자리가_남으면_1명을_더하고_모집중으로_둔다() {
		Meeting meeting = meetingWithCapacity(3);

		assertThat(this.meetingRepository.takeSeat(meeting.getId())).isEqualTo(1);

		assertSeats(meeting, 2, MeetingStatus.RECRUITING);
	}

	@Test
	void 마지막_자리를_채우면_마감이_된다() {
		Meeting meeting = meetingWithCapacity(2);

		assertThat(this.meetingRepository.takeSeat(meeting.getId())).isEqualTo(1);

		assertSeats(meeting, 2, MeetingStatus.FULL);
	}

	@Test
	void 정원이_찼으면_아무것도_바꾸지_않고_0을_돌려준다() {
		Meeting meeting = meetingWithCapacity(2);
		this.meetingRepository.takeSeat(meeting.getId());

		assertThat(this.meetingRepository.takeSeat(meeting.getId())).isZero();

		assertSeats(meeting, 2, MeetingStatus.FULL);
	}

	@Test
	void 정원_제한이_없으면_더해도_마감되지_않는다() {
		Meeting meeting = meetingWithCapacity(null);

		assertThat(this.meetingRepository.takeSeat(meeting.getId())).isEqualTo(1);

		assertSeats(meeting, 2, MeetingStatus.RECRUITING);
	}

	@Test
	void 마감된_모임에서_자리가_나면_1명을_빼고_다시_모집중이_된다() {
		Meeting meeting = meetingWithCapacity(2);
		this.meetingRepository.takeSeat(meeting.getId());

		assertThat(this.meetingRepository.releaseSeat(meeting.getId())).isEqualTo(1);

		assertSeats(meeting, 1, MeetingStatus.RECRUITING);
	}

	@Test
	void 정원_제한이_없는_모임도_자리가_나면_1명을_뺀다() {
		Meeting meeting = meetingWithCapacity(null);
		this.meetingRepository.takeSeat(meeting.getId());
		this.meetingRepository.takeSeat(meeting.getId());

		assertThat(this.meetingRepository.releaseSeat(meeting.getId())).isEqualTo(1);

		assertSeats(meeting, 2, MeetingStatus.RECRUITING);
	}

	@Test
	void 방장만_남았으면_방장_자리는_빼지_않고_0을_돌려준다() {
		Meeting meeting = meetingWithCapacity(2);

		assertThat(this.meetingRepository.releaseSeat(meeting.getId())).isZero();

		assertSeats(meeting, 1, MeetingStatus.RECRUITING);
	}

	private Meeting meetingWithCapacity(Integer capacity) {
		return fixtures.meeting(fixtures.member(), (builder) -> builder.capacity(capacity));
	}

	private void assertSeats(Meeting meeting, int approvedCount, MeetingStatus status) {
		flushAndClear();
		Meeting found = em.find(Meeting.class, meeting.getId());

		assertThat(found.getApprovedCount()).isEqualTo(approvedCount);
		assertThat(found.getStatus()).isEqualTo(status);
	}

}
