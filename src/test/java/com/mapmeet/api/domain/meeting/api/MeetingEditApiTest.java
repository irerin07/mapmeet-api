package com.mapmeet.api.domain.meeting.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.mapmeet.api.domain.meeting.domain.AgeBand;
import com.mapmeet.api.domain.meeting.domain.GenderCondition;
import com.mapmeet.api.domain.meeting.domain.JoinType;
import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.meeting.domain.MeetingStatus;
import com.mapmeet.api.domain.meeting.domain.Participation;
import com.mapmeet.api.domain.meeting.domain.ParticipationStatus;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.domain.place.domain.Place;
import com.mapmeet.api.support.IntegrationTestSupport;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;

/**
 * 모임 수정 API. 기준 시각은 TestClock 기본값 2027-01-04 10:00, 픽스처 모임은 이틀 뒤 19:00 집합. 입력 형식의 경계값은
 * 개설과 같은 요청이라 MeetingCreateRequestTest, 수정 규칙의 경계값은 MeetingEditTest가 맡는다.
 */
class MeetingEditApiTest extends IntegrationTestSupport {

	@Autowired
	JdbcTemplate jdbcTemplate;

	@Test
	void 승인된_참가자가_없으면_모든_항목을_수정하고_승인_대기_신청은_그대로_둔다() throws Exception {
		Member host = fixtures.member();
		Meeting meeting = fixtures.meeting(host);
		Participation requested = fixtures.requested(meeting, fixtures.member());
		Place newPlace = fixtures.place();
		LocalDateTime newMeetAt = LocalDateTime.of(2027, 1, 10, 12, 0);
		Map<String, Object> body = bodyOf(meeting);
		body.put("placeId", newPlace.getId());
		body.put("categoryId", fixtures.category("TALK").getId());
		body.put("title", "점심 모임");
		body.put("description", "2층에서 만나요");
		body.put("meetAt", newMeetAt.toString());
		body.put("capacity", null);
		body.put("joinType", "INSTANT");
		body.put("genderCondition", "MALE");
		body.put("ageBands", List.of("THIRTIES"));
		body.put("deadlineHoursBefore", 3);
		body.put("checkinStartMinutesBefore", 30);
		body.put("checkinEndMinutesAfter", 10);
		body.put("kakaoMapUrl", "https://kko.to/abc");

		edit(host, meeting.getId(), body).andExpect(status().isNoContent());

		Meeting edited = fixtures.find(Meeting.class, meeting.getId());
		assertThat(edited.getPlace().getId()).isEqualTo(newPlace.getId());
		assertThat(edited.getCategory().getId()).isEqualTo(fixtures.category("TALK").getId());
		assertThat(edited.getTitle()).isEqualTo("점심 모임");
		assertThat(edited.getDescription()).isEqualTo("2층에서 만나요");
		assertThat(edited.getMeetAt()).isEqualTo(newMeetAt);
		assertThat(edited.getCapacity()).isNull();
		assertThat(edited.getJoinType()).isEqualTo(JoinType.INSTANT);
		assertThat(edited.getGenderCondition()).isEqualTo(GenderCondition.MALE);
		assertThat(edited.getAgeBands()).isEqualTo(Set.of(AgeBand.THIRTIES));
		assertThat(edited.getCancelDeadlineAt()).isEqualTo(newMeetAt.minusHours(3));
		assertThat(edited.getCheckinStartAt()).isEqualTo(newMeetAt.minusMinutes(30));
		assertThat(edited.getCheckinEndAt()).isEqualTo(newMeetAt.plusMinutes(10));
		assertThat(edited.getKakaoMapUrl()).isEqualTo("https://kko.to/abc");
		assertThat(fixtures.find(Participation.class, requested.getId()).getStatus())
			.isEqualTo(ParticipationStatus.REQUESTED);
	}

	@Test
	void 로그인하지_않으면_401() throws Exception {
		Meeting meeting = fixtures.meeting(fixtures.member());

		this.mockMvc
			.perform(put("/api/meetings/{meetingId}", meeting.getId()).contentType(MediaType.APPLICATION_JSON)
				.content(json(bodyOf(meeting))))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
	}

	@Test
	void 입력값_오류는_400_VALIDATION_FAILED() throws Exception {
		Member host = fixtures.member();
		Meeting meeting = fixtures.meeting(host);
		Map<String, Object> body = bodyOf(meeting);
		body.put("title", "");

		edit(host, meeting.getId(), body).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"))
			.andExpect(jsonPath("$.error.fieldErrors[0].field").value("title"));
	}

	@Test
	void 방장이_아니면_403_NOT_MEETING_HOST() throws Exception {
		Meeting meeting = fixtures.meeting(fixtures.member());

		edit(fixtures.member(), meeting.getId(), withDescription(meeting, "남이 고친 설명")).andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.code").value("NOT_MEETING_HOST"));
		assertThat(fixtures.find(Meeting.class, meeting.getId()).getDescription()).isEqualTo("테스트 모임 설명");
	}

	@Test
	void 없는_모임이면_404_MEETING_NOT_FOUND() throws Exception {
		Member host = fixtures.member();
		Meeting meeting = fixtures.meeting(host);

		edit(host, meeting.getId() + 1000, bodyOf(meeting)).andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error.code").value("MEETING_NOT_FOUND"));
	}

	@Test
	void 집합_시각이_된_모임이면_409_MEETING_NOT_EDITABLE() throws Exception {
		Member host = fixtures.member();
		Meeting meeting = fixtures.meeting(host);
		clock.set(meeting.getMeetAt());

		edit(host, meeting.getId(), withDescription(meeting, "늦은 설명")).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("MEETING_NOT_EDITABLE"));
		assertThat(fixtures.find(Meeting.class, meeting.getId()).getDescription()).isEqualTo("테스트 모임 설명");
	}

	@Test
	void 승인된_참가자가_있어도_설명과_정원은_수정하고_정원을_늘리면_다시_모집중이_된다() throws Exception {
		Member host = fixtures.member();
		Meeting meeting = fixtures.meeting(host, (m) -> m.capacity(2));
		fixtures.approved(meeting, fixtures.member());
		Map<String, Object> body = withDescription(meeting, "2층에서 만나요");
		body.put("capacity", 3);

		edit(host, meeting.getId(), body).andExpect(status().isNoContent());

		Meeting edited = fixtures.find(Meeting.class, meeting.getId());
		assertThat(edited.getDescription()).isEqualTo("2층에서 만나요");
		assertThat(edited.getCapacity()).isEqualTo(3);
		assertThat(edited.getApprovedCount()).isEqualTo(2);
		assertThat(edited.getStatus()).isEqualTo(MeetingStatus.RECRUITING);
	}

	@Test
	void 승인된_참가자가_있으면_다른_항목은_바꿀_수_없어_409_MEETING_HAS_PARTICIPANTS() throws Exception {
		Member host = fixtures.member();
		Meeting meeting = fixtures.meeting(host);
		fixtures.approved(meeting, fixtures.member());
		Map<String, Object> body = withDescription(meeting, "2층에서 만나요");
		body.put("title", "점심 모임");

		edit(host, meeting.getId(), body).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("MEETING_HAS_PARTICIPANTS"));
		assertThat(fixtures.find(Meeting.class, meeting.getId()).getDescription()).isEqualTo("테스트 모임 설명");
	}

	@Test
	void 정원을_현재_인원보다_적게_줄이면_409_CAPACITY_BELOW_APPROVED() throws Exception {
		Member host = fixtures.member();
		Meeting meeting = fixtures.meeting(host);
		fixtures.approved(meeting, fixtures.member());
		fixtures.approved(meeting, fixtures.member());
		Map<String, Object> body = bodyOf(meeting);
		body.put("capacity", 2);

		edit(host, meeting.getId(), body).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("CAPACITY_BELOW_APPROVED"));
	}

	@Test
	void 바꾼_일정의_신청_마감이_이미_지났으면_400_APPLICATION_DEADLINE_PASSED() throws Exception {
		Member host = fixtures.member();
		Meeting meeting = fixtures.meeting(host);
		Map<String, Object> body = bodyOf(meeting);
		body.put("meetAt", clock.now().plusHours(2).toString());

		edit(host, meeting.getId(), body).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("APPLICATION_DEADLINE_PASSED"));
	}

	@Test
	void 집합_날짜를_2개월_뒤_날짜보다_늦게_바꾸면_400_MEET_AT_TOO_FAR() throws Exception {
		Member host = fixtures.member();
		Meeting meeting = fixtures.meeting(host);
		Map<String, Object> body = bodyOf(meeting);
		body.put("meetAt", "2027-03-05T19:00:00");

		edit(host, meeting.getId(), body).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("MEET_AT_TOO_FAR"));
	}

	@Test
	void 방장이_바꾼_참가_조건에_맞지_않으면_400_HOST_NOT_ELIGIBLE() throws Exception {
		Member host = fixtures.member();
		Meeting meeting = fixtures.meeting(host);
		Map<String, Object> body = bodyOf(meeting);
		body.put("genderCondition", "FEMALE");

		edit(host, meeting.getId(), body).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("HOST_NOT_ELIGIBLE"));
	}

	@Test
	void 내_다른_모임과_같은_집합_시각으로_바꾸면_409_HOST_SCHEDULE_CONFLICT() throws Exception {
		Member host = fixtures.member();
		Meeting meeting = fixtures.meeting(host);
		LocalDateTime otherMeetAt = meeting.getMeetAt().plusDays(1);
		fixtures.meeting(host,
				(m) -> m.meetAt(otherMeetAt)
					.cancelDeadlineAt(otherMeetAt.minusHours(2))
					.checkinStartAt(otherMeetAt.minusMinutes(20))
					.checkinEndAt(otherMeetAt.plusMinutes(40)));
		Map<String, Object> body = bodyOf(meeting);
		body.put("meetAt", otherMeetAt.toString());

		edit(host, meeting.getId(), body).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("HOST_SCHEDULE_CONFLICT"));
	}

	@Test
	void 집합_시각은_그대로_두고_신청_마감과_체크인만_바꿀_수_있다() throws Exception {
		Member host = fixtures.member();
		Meeting meeting = fixtures.meeting(host);
		Map<String, Object> body = bodyOf(meeting);
		body.put("deadlineHoursBefore", 5);
		body.put("checkinEndMinutesAfter", 60);

		edit(host, meeting.getId(), body).andExpect(status().isNoContent());

		Meeting edited = fixtures.find(Meeting.class, meeting.getId());
		assertThat(edited.getCancelDeadlineAt()).isEqualTo(meeting.getMeetAt().minusHours(5));
		assertThat(edited.getCheckinEndAt()).isEqualTo(meeting.getMeetAt().plusMinutes(60));
	}

	@Test
	void 방장_연령대는_바꾼_모임_날짜의_만_나이로_판정한다() throws Exception {
		Member host = fixtures.member((m) -> m.birthDate(LocalDate.of(1997, 1, 9)));
		Meeting meeting = fixtures.meeting(host, (m) -> m.ageBands(Set.of(AgeBand.TWENTIES)));
		Map<String, Object> body = bodyOf(meeting);
		body.put("meetAt", "2027-01-10T19:00:00");

		edit(host, meeting.getId(), body).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("HOST_NOT_ELIGIBLE"));
	}

	@Test
	void 없는_장소로_바꾸면_404_PLACE_NOT_FOUND() throws Exception {
		Member host = fixtures.member();
		Meeting meeting = fixtures.meeting(host);
		Map<String, Object> body = bodyOf(meeting);
		body.put("placeId", meeting.getPlace().getId() + 1000);

		edit(host, meeting.getId(), body).andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error.code").value("PLACE_NOT_FOUND"));
	}

	@Test
	void 없는_카테고리로_바꾸면_404_CATEGORY_NOT_FOUND() throws Exception {
		Member host = fixtures.member();
		Meeting meeting = fixtures.meeting(host);
		Map<String, Object> body = bodyOf(meeting);
		body.put("categoryId", 99999);

		edit(host, meeting.getId(), body).andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error.code").value("CATEGORY_NOT_FOUND"));
	}

	@Test
	void 신청_마감이_지나고_장소와_카테고리가_숨겨졌어도_바꾸지_않으면_설명을_수정할_수_있다() throws Exception {
		Member host = fixtures.member();
		Meeting meeting = fixtures.meeting(host);
		clock.set(meeting.getCancelDeadlineAt().plusMinutes(1));
		this.jdbcTemplate.update("update place set active = false where id = ?", meeting.getPlace().getId());
		this.jdbcTemplate.update("update category set active = false where id = ?", meeting.getCategory().getId());

		try {
			edit(host, meeting.getId(), withDescription(meeting, "2층에서 만나요")).andExpect(status().isNoContent());
		}
		finally {
			// 카테고리는 Flyway가 넣은 데이터라 테스트 뒤에 지워지지 않는다
			this.jdbcTemplate.update("update category set active = true where id = ?", meeting.getCategory().getId());
		}

		assertThat(fixtures.find(Meeting.class, meeting.getId()).getDescription()).isEqualTo("2층에서 만나요");
	}

	/** 일정을 미루면 신청 마감도 미뤄져, 거절됐어야 할 신청이 되살아난다. 자동 거절 작업이 돌기 전이어도 결과가 같아야 한다 */
	@Test
	void 신청_마감이_지난_모임의_일정을_바꾸면_남은_승인_대기_신청은_자동_거절된다() throws Exception {
		Member host = fixtures.member();
		Meeting meeting = fixtures.meeting(host);
		Participation overdue = fixtures.requested(meeting, fixtures.member());
		Participation ofOtherMeeting = fixtures.requested(fixtures.meeting(fixtures.member()), fixtures.member());
		clock.set(meeting.getCancelDeadlineAt());
		Map<String, Object> body = bodyOf(meeting);
		body.put("meetAt", meeting.getMeetAt().plusDays(1).toString());

		edit(host, meeting.getId(), body).andExpect(status().isNoContent());

		Participation rejected = fixtures.find(Participation.class, overdue.getId());
		assertThat(rejected.getStatus()).isEqualTo(ParticipationStatus.REJECTED);
		assertThat(rejected.isAutoRejected()).isTrue();
		assertThat(fixtures.find(Meeting.class, meeting.getId()).getMeetAt())
			.isEqualTo(meeting.getMeetAt().plusDays(1));
		assertThat(fixtures.find(Participation.class, ofOtherMeeting.getId()).getStatus())
			.isEqualTo(ParticipationStatus.REQUESTED);
	}

	@Test
	void 방장이_아니면_신청_마감이_지났어도_남은_신청을_거절하지_않는다() throws Exception {
		Meeting meeting = fixtures.meeting(fixtures.member());
		Participation overdue = fixtures.requested(meeting, fixtures.member());
		clock.set(meeting.getCancelDeadlineAt());

		edit(fixtures.member(), meeting.getId(), bodyOf(meeting)).andExpect(status().isForbidden());

		assertThat(fixtures.find(Participation.class, overdue.getId()).getStatus())
			.isEqualTo(ParticipationStatus.REQUESTED);
	}

	/** 종료된 모임의 방장은 탈퇴할 수 있고, 액세스 토큰은 탈퇴한 뒤에도 만료까지 남는다 */
	@Test
	void 탈퇴한_방장의_남은_토큰이면_401이고_남은_신청을_거절하지_않는다() throws Exception {
		Member host = fixtures.member();
		Meeting meeting = fixtures.meeting(host);
		Participation overdue = fixtures.requested(meeting, fixtures.member());
		clock.set(meeting.getCancelDeadlineAt());
		this.jdbcTemplate.update("update meeting set status = 'ENDED', ended_at = ? where id = ?",
				LocalDateTime.now(clock), meeting.getId());
		this.jdbcTemplate.update("call withdraw_member(?, ?)", host.getId(), LocalDateTime.now(clock));

		edit(host, meeting.getId(), bodyOf(meeting)).andExpect(status().isUnauthorized());

		assertThat(fixtures.find(Participation.class, overdue.getId()).getStatus())
			.isEqualTo(ParticipationStatus.REQUESTED);
	}

	@Test
	void 신청_마감_뒤_일정을_미루면_자동_거절된_회원이_다시_신청할_수_있다() throws Exception {
		Member host = fixtures.member();
		Member applicant = fixtures.member();
		Meeting meeting = fixtures.meeting(host);
		fixtures.requested(meeting, applicant);
		clock.set(meeting.getCancelDeadlineAt());
		Map<String, Object> body = bodyOf(meeting);
		body.put("meetAt", meeting.getMeetAt().plusDays(1).toString());

		edit(host, meeting.getId(), body).andExpect(status().isNoContent());

		this.mockMvc.perform(post("/api/meetings/{meetingId}/participations", meeting.getId()).with(auth.as(applicant)))
			.andExpect(status().isCreated());
	}

	private ResultActions edit(Member member, long meetingId, Map<String, Object> body) throws Exception {
		return this.mockMvc.perform(put("/api/meetings/{meetingId}", meetingId).with(auth.as(member))
			.contentType(MediaType.APPLICATION_JSON)
			.content(json(body)));
	}

	private static Map<String, Object> withDescription(Meeting meeting, String description) {
		Map<String, Object> body = bodyOf(meeting);
		body.put("description", description);
		return body;
	}

	/** 지금 모임과 똑같은 요청 본문 (픽스처 기본 시각 간격). 테스트마다 필요한 칸만 바꾼다 */
	private static Map<String, Object> bodyOf(Meeting meeting) {
		Map<String, Object> body = new LinkedHashMap<>();
		body.put("placeId", meeting.getPlace().getId());
		body.put("categoryId", meeting.getCategory().getId());
		body.put("title", meeting.getTitle());
		body.put("description", meeting.getDescription());
		body.put("meetAt", meeting.getMeetAt().toString());
		body.put("capacity", meeting.getCapacity());
		body.put("joinType", meeting.getJoinType().name());
		body.put("genderCondition", meeting.getGenderCondition().name());
		body.put("ageBands", meeting.getAgeBands().stream().map(AgeBand::name).toList());
		body.put("deadlineHoursBefore", 2);
		body.put("checkinStartMinutesBefore", 20);
		body.put("checkinEndMinutesAfter", 40);
		body.put("kakaoMapUrl", meeting.getKakaoMapUrl());
		return body;
	}

	private static String json(Map<String, Object> body) {
		return JsonMapper.shared().writeValueAsString(body);
	}

}
