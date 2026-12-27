package com.mapmeet.api.domain.meeting.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import com.jayway.jsonpath.JsonPath;
import com.mapmeet.api.domain.meeting.domain.GenderCondition;
import com.mapmeet.api.domain.meeting.domain.JoinType;
import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.meeting.domain.MeetingStatus;
import com.mapmeet.api.domain.meeting.domain.Participation;
import com.mapmeet.api.domain.meeting.domain.ParticipationRole;
import com.mapmeet.api.domain.meeting.domain.ParticipationStatus;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.support.IntegrationTestSupport;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;

/**
 * 참가 신청 API. 기준 시각은 TestClock 기본값 2027-01-04 10:00, 픽스처 모임은 이틀 뒤 19:00 집합·2시간 전 신청 마감.
 * 규칙의 경계값은 MeetingApplicationTest, ApplicationHistoryTest가 맡는다.
 */
class ParticipationApplyApiTest extends IntegrationTestSupport {

	@Autowired
	JdbcTemplate jdbcTemplate;

	@Test
	void 승인제_모임에_신청하면_승인_대기로_남고_승인_인원은_그대로다() throws Exception {
		Meeting meeting = fixtures.meeting(fixtures.member());
		Member member = fixtures.member();

		String response = apply(member, meeting.getId()).andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.status").value("REQUESTED"))
			.andReturn()
			.getResponse()
			.getContentAsString();

		long participationId = ((Number) JsonPath.read(response, "$.data.participationId")).longValue();
		Participation participation = fixtures.find(Participation.class, participationId);
		assertThat(participation.getMeeting().getId()).isEqualTo(meeting.getId());
		assertThat(participation.getMember().getId()).isEqualTo(member.getId());
		assertThat(participation.getRole()).isEqualTo(ParticipationRole.PARTICIPANT);
		assertThat(participation.getStatus()).isEqualTo(ParticipationStatus.REQUESTED);
		assertThat(fixtures.find(Meeting.class, meeting.getId()).getApprovedCount()).isEqualTo(1);
	}

	@Test
	void 바로_입장_모임은_신청_즉시_승인되고_마지막_자리면_마감된다() throws Exception {
		Meeting meeting = fixtures.meeting(fixtures.member(),
				(builder) -> builder.joinType(JoinType.INSTANT).capacity(2));
		Member member = fixtures.member();

		apply(member, meeting.getId()).andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.status").value("APPROVED"));

		assertThat(statusesOf(meeting, member)).containsExactly("APPROVED");
		Meeting joined = fixtures.find(Meeting.class, meeting.getId());
		assertThat(joined.getApprovedCount()).isEqualTo(2);
		assertThat(joined.getStatus()).isEqualTo(MeetingStatus.FULL);
	}

	@Test
	void 로그인하지_않으면_401() throws Exception {
		Meeting meeting = fixtures.meeting(fixtures.member());

		this.mockMvc.perform(post("/api/meetings/{meetingId}/participations", meeting.getId()))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
	}

	@Test
	void 없는_모임이면_404_MEETING_NOT_FOUND() throws Exception {
		Meeting meeting = fixtures.meeting(fixtures.member());

		apply(fixtures.member(), meeting.getId() + 1000).andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error.code").value("MEETING_NOT_FOUND"));
	}

	@Test
	void 방장이_자기_모임에_신청하면_409_HOST_CANNOT_APPLY() throws Exception {
		Member host = fixtures.member();
		Meeting meeting = fixtures.meeting(host);

		assertRejected(host, meeting, 409, "HOST_CANNOT_APPLY");
	}

	@Test
	void 영구_정지된_회원의_남은_토큰이면_403_BANNED_MEMBER() throws Exception {
		Meeting meeting = fixtures.meeting(fixtures.member());
		Member member = fixtures.member();
		this.jdbcTemplate.update("update member set status = 'BANNED' where id = ?", member.getId());

		assertRejected(member, meeting, 403, "BANNED_MEMBER");
	}

	@Test
	void 참가_제한_중이면_403_MEMBER_RESTRICTED() throws Exception {
		Meeting meeting = fixtures.meeting(fixtures.member());
		Member member = fixtures.member();
		this.jdbcTemplate.update("update member set restricted_until = ? where id = ?", clock.now().plusMinutes(1),
				member.getId());

		assertRejected(member, meeting, 403, "MEMBER_RESTRICTED");
	}

	@Test
	void 모임_개설만_제한된_회원은_신청할_수_있다() throws Exception {
		Meeting meeting = fixtures.meeting(fixtures.member());
		Member member = fixtures.member();
		this.jdbcTemplate.update("update member set create_restricted_until = ? where id = ?", clock.now().plusDays(7),
				member.getId());

		apply(member, meeting.getId()).andExpect(status().isCreated());
	}

	@Test
	void 종료된_모임이면_409_MEETING_NOT_ACTIVE() throws Exception {
		Meeting meeting = fixtures.meeting(fixtures.member());
		this.jdbcTemplate.update("update meeting set status = 'ENDED' where id = ?", meeting.getId());

		assertRejected(fixtures.member(), meeting, 409, "MEETING_NOT_ACTIVE");
	}

	@Test
	void 숨긴_장소의_모임이면_409_MEETING_PLACE_HIDDEN() throws Exception {
		Meeting meeting = fixtures.meeting(fixtures.member());
		this.jdbcTemplate.update("update place set active = false where id = ?", meeting.getPlace().getId());

		assertRejected(fixtures.member(), meeting, 409, "MEETING_PLACE_HIDDEN");
	}

	@Test
	void 신청_마감_시각이_되면_409_APPLICATION_CLOSED() throws Exception {
		Meeting meeting = fixtures.meeting(fixtures.member());
		clock.set(meeting.getCancelDeadlineAt());

		assertRejected(fixtures.member(), meeting, 409, "APPLICATION_CLOSED");
	}

	@Test
	void 승인제_모임도_정원이_찼으면_409_MEETING_FULL() throws Exception {
		Meeting meeting = fixtures.meeting(fixtures.member(), (builder) -> builder.capacity(2));
		fixtures.approved(meeting, fixtures.member());

		assertRejected(fixtures.member(), meeting, 409, "MEETING_FULL");
	}

	@Test
	void 성별_연령대_조건에_맞지_않으면_403_PARTICIPATION_CONDITION_NOT_MET() throws Exception {
		Meeting meeting = fixtures.meeting(fixtures.member(),
				(builder) -> builder.genderCondition(GenderCondition.FEMALE));

		assertRejected(fixtures.member(), meeting, 403, "PARTICIPATION_CONDITION_NOT_MET");
	}

	@Test
	void 이미_신청한_모임이면_409_ALREADY_APPLIED() throws Exception {
		Meeting meeting = fixtures.meeting(fixtures.member());
		Member member = fixtures.member();
		fixtures.requested(meeting, member);

		apply(member, meeting.getId()).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("ALREADY_APPLIED"));
		assertThat(statusesOf(meeting, member)).containsExactly("REQUESTED");
	}

	/** 자동 거절 작업이 돌기 전이어도 이미 거절된 신청이다. 내 모임과 참가 취소도 그렇게 답한다 */
	@Test
	void 승인받지_못한_채_신청_마감이_지난_뒤_다시_신청하면_409_APPLICATION_CLOSED() throws Exception {
		Meeting meeting = fixtures.meeting(fixtures.member());
		Member member = fixtures.member();
		fixtures.requested(meeting, member);
		clock.set(meeting.getCancelDeadlineAt());

		apply(member, meeting.getId()).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("APPLICATION_CLOSED"));
	}

	@Test
	void 승인된_참가자가_정원이_찬_뒤_다시_신청하면_정원이_아니라_이미_신청했다고_알린다() throws Exception {
		Meeting meeting = fixtures.meeting(fixtures.member(), (builder) -> builder.capacity(2));
		Member member = fixtures.member();
		fixtures.approved(meeting, member);

		apply(member, meeting.getId()).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("ALREADY_APPLIED"));
	}

	@Test
	void 거절된_모임이면_409_REAPPLY_REJECTED() throws Exception {
		Meeting meeting = fixtures.meeting(fixtures.member());
		Member member = fixtures.member();
		requestedThen("REJECTED", meeting, member);

		apply(member, meeting.getId()).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("REAPPLY_REJECTED"));
		assertThat(statusesOf(meeting, member)).containsExactly("REJECTED");
	}

	@Test
	void 취소를_3번_한_모임이면_409_REAPPLY_CANCEL_LIMIT이고_다른_모임에는_신청할_수_있다() throws Exception {
		Meeting meeting = fixtures.meeting(fixtures.member());
		Member member = fixtures.member();
		for (int i = 0; i < 3; i++) {
			requestedThen("CANCELED", meeting, member);
		}

		apply(member, meeting.getId()).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("REAPPLY_CANCEL_LIMIT"));
		apply(member, fixtures.meeting(fixtures.member()).getId()).andExpect(status().isCreated());
	}

	/** 신청이 거부되고 참가 행이 남지 않는다. 방장의 방장 행은 그대로다 */
	private void assertRejected(Member member, Meeting meeting, int status, String code) throws Exception {
		List<String> before = statusesOf(meeting, member);

		apply(member, meeting.getId()).andExpect(status().is(status)).andExpect(jsonPath("$.error.code").value(code));

		assertThat(statusesOf(meeting, member)).isEqualTo(before);
	}

	/** 취소 API가 아직 없어 상태를 직접 바꾼다 */
	private void requestedThen(String status, Meeting meeting, Member member) {
		Participation participation = fixtures.requested(meeting, member);
		this.jdbcTemplate.update("update participation set status = ? where id = ?", status, participation.getId());
	}

	private ResultActions apply(Member member, long meetingId) throws Exception {
		return this.mockMvc.perform(post("/api/meetings/{meetingId}/participations", meetingId).with(auth.as(member)));
	}

	/** 이 회원이 이 모임에 낸 신청들의 상태 (방장 행 포함, 먼저 신청한 순) */
	private List<String> statusesOf(Meeting meeting, Member member) {
		return this.jdbcTemplate.queryForList(
				"select status from participation where meeting_id = ? and member_id = ? order by id", String.class,
				meeting.getId(), member.getId());
	}

}
