package com.mapmeet.api.domain.meeting.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;

import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.meeting.domain.MeetingStatus;
import com.mapmeet.api.domain.meeting.domain.Participation;
import com.mapmeet.api.domain.meeting.domain.ParticipationStatus;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.support.IntegrationTestSupport;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;

/**
 * 참가 취소 API. 기준 시각은 TestClock 기본값 2027-01-04 10:00, 픽스처 모임은 이틀 뒤 19:00 집합·2시간 전 신청 마감.
 * 시각의 경계값은 ParticipationCancelTest가 맡는다.
 */
class ParticipationCancelApiTest extends IntegrationTestSupport {

	@Autowired
	JdbcTemplate jdbcTemplate;

	@Test
	void 승인_대기_신청을_취소하면_취소_상태가_되고_승인_인원은_그대로다() throws Exception {
		Meeting meeting = fixtures.meeting(fixtures.member());
		Member member = fixtures.member();
		Participation participation = fixtures.requested(meeting, member);

		cancel(member, meeting).andExpect(status().isNoContent());

		Participation canceled = fixtures.find(Participation.class, participation.getId());
		assertThat(canceled.getStatus()).isEqualTo(ParticipationStatus.CANCELED);
		assertThat(canceled.getCanceledAt()).isEqualTo(clock.now());
		assertThat(fixtures.find(Meeting.class, meeting.getId()).getApprovedCount()).isEqualTo(1);
	}

	@Test
	void 로그인하지_않으면_401() throws Exception {
		Meeting meeting = fixtures.meeting(fixtures.member());

		this.mockMvc.perform(post("/api/meetings/{meetingId}/participations/me/cancel", meeting.getId()))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
	}

	@Test
	void 없는_모임이면_404_MEETING_NOT_FOUND() throws Exception {
		this.mockMvc
			.perform(post("/api/meetings/{meetingId}/participations/me/cancel", Long.MAX_VALUE)
				.with(auth.as(fixtures.member())))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error.code").value("MEETING_NOT_FOUND"));
	}

	@Test
	void 이_모임에_신청하지_않았으면_404_PARTICIPATION_NOT_FOUND() throws Exception {
		Meeting meeting = fixtures.meeting(fixtures.member());
		Participation others = fixtures.requested(meeting, fixtures.member());

		cancel(fixtures.member(), meeting).andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error.code").value("PARTICIPATION_NOT_FOUND"));
		assertThat(fixtures.find(Participation.class, others.getId()).getStatus())
			.isEqualTo(ParticipationStatus.REQUESTED);
	}

	@Test
	void 승인된_참가자가_취소하면_자리가_나고_마감이_모집중으로_바뀐다() throws Exception {
		Meeting meeting = fixtures.meeting(fixtures.member(), (builder) -> builder.capacity(2));
		Member member = fixtures.member();
		Participation participation = fixtures.approved(meeting, member);

		cancel(member, meeting).andExpect(status().isNoContent());

		assertThat(fixtures.find(Participation.class, participation.getId()).getStatus())
			.isEqualTo(ParticipationStatus.CANCELED);
		Meeting reopened = fixtures.find(Meeting.class, meeting.getId());
		assertThat(reopened.getApprovedCount()).isEqualTo(1);
		assertThat(reopened.getStatus()).isEqualTo(MeetingStatus.RECRUITING);
	}

	@Test
	void 늦은_취소는_위반_기록이_1건_남고_자리도_난다() throws Exception {
		Meeting meeting = fixtures.meeting(fixtures.member());
		Member member = fixtures.member();
		Participation participation = fixtures.approved(meeting, member);
		clock.set(meeting.getCancelDeadlineAt());

		cancel(member, meeting).andExpect(status().isNoContent());

		assertThat(fixtures.find(Participation.class, participation.getId()).isLateCancel()).isTrue();
		assertThat(penaltyEvents()).singleElement()
			.satisfies((event) -> assertThat(event).containsEntry("type", "LATE_CANCEL")
				.containsEntry("member_id", member.getId())
				.containsEntry("participation_id", participation.getId())
				.containsEntry("occurred_at", meeting.getCancelDeadlineAt())
				.containsEntry("revoked_at", null));
		assertThat(fixtures.find(Meeting.class, meeting.getId()).getApprovedCount()).isEqualTo(1);
	}

	@Test
	void 신청_마감_전에_취소하면_위반_기록이_남지_않는다() throws Exception {
		Meeting meeting = fixtures.meeting(fixtures.member());
		Member member = fixtures.member();
		fixtures.approved(meeting, member);

		cancel(member, meeting).andExpect(status().isNoContent());

		assertThat(penaltyEvents()).isEmpty();
	}

	@Test
	void 방장은_참가를_취소할_수_없어_409_HOST_CANNOT_CANCEL_PARTICIPATION() throws Exception {
		Member host = fixtures.member();
		Meeting meeting = fixtures.meeting(host);
		fixtures.approved(meeting, fixtures.member());

		cancel(host, meeting).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("HOST_CANNOT_CANCEL_PARTICIPATION"));
		assertThat(fixtures.find(Meeting.class, meeting.getId()).getApprovedCount()).isEqualTo(2);
	}

	@Test
	void 집합_10분_전이_되면_취소할_수_없어_409_PARTICIPATION_CANCEL_CLOSED() throws Exception {
		Meeting meeting = fixtures.meeting(fixtures.member());
		Member member = fixtures.member();
		Participation participation = fixtures.approved(meeting, member);
		clock.set(meeting.getMeetAt().minusMinutes(10));

		cancel(member, meeting).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("PARTICIPATION_CANCEL_CLOSED"));
		assertThat(fixtures.find(Participation.class, participation.getId()).getStatus())
			.isEqualTo(ParticipationStatus.APPROVED);
		assertThat(penaltyEvents()).isEmpty();
	}

	@Test
	void 마감이_지난_승인_대기_신청은_거절된_것으로_보아_409_APPLICATION_CLOSED() throws Exception {
		Meeting meeting = fixtures.meeting(fixtures.member());
		Member member = fixtures.member();
		Participation participation = fixtures.requested(meeting, member);
		clock.set(meeting.getCancelDeadlineAt());

		cancel(member, meeting).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("APPLICATION_CLOSED"));
		assertThat(fixtures.find(Participation.class, participation.getId()).getStatus())
			.isEqualTo(ParticipationStatus.REQUESTED);
		assertThat(penaltyEvents()).isEmpty();
	}

	@Test
	void 종료된_모임이면_409_MEETING_NOT_ACTIVE() throws Exception {
		Meeting meeting = fixtures.meeting(fixtures.member());
		Member member = fixtures.member();
		Participation participation = fixtures.approved(meeting, member);
		this.jdbcTemplate.update("update meeting set status = 'ENDED' where id = ?", meeting.getId());

		cancel(member, meeting).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("MEETING_NOT_ACTIVE"));
		assertThat(fixtures.find(Participation.class, participation.getId()).getStatus())
			.isEqualTo(ParticipationStatus.APPROVED);
	}

	@Test
	void 신청과_취소를_3번_한_모임에는_다시_신청할_수_없다() throws Exception {
		Meeting meeting = fixtures.meeting(fixtures.member());
		Member member = fixtures.member();
		for (int i = 0; i < 3; i++) {
			apply(member, meeting).andExpect(status().isCreated());
			cancel(member, meeting).andExpect(status().isNoContent());
		}

		apply(member, meeting).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("REAPPLY_CANCEL_LIMIT"));
	}

	private ResultActions apply(Member member, Meeting meeting) throws Exception {
		return this.mockMvc
			.perform(post("/api/meetings/{meetingId}/participations", meeting.getId()).with(auth.as(member)));
	}

	private List<Map<String, Object>> penaltyEvents() {
		return this.jdbcTemplate.queryForList("select * from penalty_event");
	}

	private ResultActions cancel(Member member, Meeting meeting) throws Exception {
		return this.mockMvc
			.perform(post("/api/meetings/{meetingId}/participations/me/cancel", meeting.getId()).with(auth.as(member)));
	}

}
