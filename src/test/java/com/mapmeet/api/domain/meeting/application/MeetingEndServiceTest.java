package com.mapmeet.api.domain.meeting.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;

import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.support.IntegrationTestSupport;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;

/** 자동 종료할 모임을 찾은 뒤 잠그기까지 상황이 바뀐 경우. 방장 종료는 MeetingEndApiTest가 맡는다 */
class MeetingEndServiceTest extends IntegrationTestSupport {

	@Autowired
	MeetingEndService service;

	@Test
	void 찾은_뒤_방장이_종료한_모임은_종료_시각을_바꾸지_않는다() {
		Member host = fixtures.member();
		Meeting meeting = fixtures.meeting(host);
		LocalDateTime endedByHostAt = meeting.getMeetAt().plusHours(48);
		clock.set(endedByHostAt);
		this.service.end(host.getId(), meeting.getId());

		this.service.endAutomatically(meeting.getId(), endedByHostAt.plusMinutes(1));

		assertThat(fixtures.find(Meeting.class, meeting.getId()).getEndedAt()).isEqualTo(endedByHostAt);
	}

}
