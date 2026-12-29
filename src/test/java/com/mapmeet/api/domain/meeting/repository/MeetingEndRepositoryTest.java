package com.mapmeet.api.domain.meeting.repository;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;

import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.meeting.domain.MeetingStatus;
import com.mapmeet.api.support.RepositoryTestSupport;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;

/** 모집중·마감인 모임만 종료하는 조건부 UPDATE. 이미 끝난 모임은 0을 돌려주고 그대로 둔다 */
class MeetingEndRepositoryTest extends RepositoryTestSupport {

	@Autowired
	MeetingRepository meetingRepository;

	@Test
	void 종료하면_종료_상태와_시각이_남고_더는_취소할_수_없다() {
		Meeting meeting = fixtures.meeting(fixtures.member());
		LocalDateTime now = meeting.getMeetAt().plusHours(1);

		assertThat(this.meetingRepository.endActive(meeting.getId(), now)).isOne();

		Meeting ended = find(meeting);
		assertThat(ended.getStatus()).isEqualTo(MeetingStatus.ENDED);
		assertThat(ended.getEndedAt()).isEqualTo(now);
		assertThat(ended.getUpdatedAt()).isEqualTo(now);
		assertThat(ended.isActive()).isFalse();
		assertThat(ended.isCancelableAt(now)).isFalse();
	}

	@Test
	void 정원이_차_마감된_모임도_종료한다() {
		Meeting meeting = fixtures.meeting(fixtures.member(), (builder) -> builder.capacity(2));
		fixtures.approved(meeting, fixtures.member());

		assertThat(this.meetingRepository.endActive(meeting.getId(), meeting.getMeetAt())).isOne();

		assertThat(find(meeting).getStatus()).isEqualTo(MeetingStatus.ENDED);
	}

	@Test
	void 취소된_모임은_종료하지_않는다() {
		Meeting meeting = fixtures.meeting(fixtures.member());
		meeting.cancelWithoutParticipants(clock.now());
		flushAndClear();

		assertThat(this.meetingRepository.endActive(meeting.getId(), clock.now())).isZero();

		assertThat(find(meeting).getStatus()).isEqualTo(MeetingStatus.CANCELED);
	}

	private Meeting find(Meeting meeting) {
		return fixtures.find(Meeting.class, meeting.getId());
	}

}
