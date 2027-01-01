package com.mapmeet.api.domain.meeting.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import com.jayway.jsonpath.JsonPath;
import com.mapmeet.api.domain.category.domain.Category;
import com.mapmeet.api.domain.meeting.domain.AgeBand;
import com.mapmeet.api.domain.meeting.domain.GenderCondition;
import com.mapmeet.api.domain.meeting.domain.JoinType;
import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.meeting.domain.MeetingStatus;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.domain.place.domain.Place;
import com.mapmeet.api.global.common.Gender;
import com.mapmeet.api.support.IntegrationTestSupport;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;

/**
 * 모임 개설 API. 기준 시각은 TestClock 기본값 2027-01-04 10:00. 입력 형식의 경계값은 MeetingCreateRequestTest,
 * 시각·조건 판정의 경계값은 도메인 단위 테스트가 맡고, 여기서는 정상 흐름과 오류 코드마다 대표 사례를 본다.
 */
class MeetingCreateApiTest extends IntegrationTestSupport {

	private static final LocalDateTime MEET_AT = LocalDateTime.of(2027, 1, 10, 19, 0);

	@Autowired
	JdbcTemplate jdbcTemplate;

	@Test
	void 모임을_개설하면_201과_모임_ID를_돌려주고_방장이_승인된_참가자로_들어간다() throws Exception {
		Member host = fixtures.member();
		Map<String, Object> body = body(fixtures.place(), fixtures.category("FOOD"));

		ResultActions result = create(host, body).andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.meetingId").isNumber());

		long meetingId = meetingIdOf(result);
		Meeting meeting = fixtures.find(Meeting.class, meetingId);
		assertThat(meeting.getHost().getId()).isEqualTo(host.getId());
		assertThat(meeting.getTitle()).isEqualTo("저녁 모임");
		assertThat(meeting.getStatus()).isEqualTo(MeetingStatus.RECRUITING);
		assertThat(meeting.getCapacity()).isEqualTo(4);
		assertThat(meeting.getApprovedCount()).isEqualTo(1);
		assertThat(meeting.getMeetAt()).isEqualTo(MEET_AT);
		assertThat(meeting.getCancelDeadlineAt()).isEqualTo(MEET_AT.minusHours(2));
		assertThat(meeting.getCheckinStartAt()).isEqualTo(MEET_AT.minusMinutes(20));
		assertThat(meeting.getCheckinEndAt()).isEqualTo(MEET_AT.plusMinutes(40));
		assertThat(this.jdbcTemplate
			.queryForList("select member_id, role, status from participation where meeting_id = ?", meetingId))
			.containsExactly(Map.of("member_id", host.getId(), "role", "HOST", "status", "APPROVED"));
	}

	@Test
	void 정원을_비우면_정원_제한_없는_모임이_된다() throws Exception {
		Member host = fixtures.member();
		Map<String, Object> body = body(fixtures.place(), fixtures.category("FOOD"));
		body.put("capacity", null);

		ResultActions result = create(host, body).andExpect(status().isCreated());

		assertThat(fixtures.find(Meeting.class, meetingIdOf(result)).getCapacity()).isNull();
	}

	@Test
	void 개설할_때_고른_참가_방식과_참가_조건과_카카오맵_링크가_저장된다() throws Exception {
		Member host = fixtures.member((m) -> m.gender(Gender.FEMALE).birthDate(LocalDate.of(1995, 1, 1)));
		Map<String, Object> body = body(fixtures.place(), fixtures.category("FOOD"));
		body.put("joinType", "INSTANT");
		body.put("genderCondition", "FEMALE");
		body.put("ageBands", List.of("THIRTIES", "FORTIES"));
		body.put("kakaoMapUrl", "https://kko.to/AbCdEf");

		ResultActions result = create(host, body).andExpect(status().isCreated());

		Meeting meeting = fixtures.find(Meeting.class, meetingIdOf(result));
		assertThat(meeting.getJoinType()).isEqualTo(JoinType.INSTANT);
		assertThat(meeting.getGenderCondition()).isEqualTo(GenderCondition.FEMALE);
		assertThat(meeting.getAgeBands()).containsExactlyInAnyOrder(AgeBand.THIRTIES, AgeBand.FORTIES);
		assertThat(meeting.getKakaoMapUrl()).isEqualTo("https://kko.to/AbCdEf");
	}

	@Test
	void 로그인하지_않으면_401() throws Exception {
		Map<String, Object> body = body(fixtures.place(), fixtures.category("FOOD"));

		this.mockMvc.perform(post("/api/meetings").contentType(MediaType.APPLICATION_JSON).content(json(body)))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
	}

	@Test
	void 입력값_오류는_400_VALIDATION_FAILED로_칸별_오류를_알린다() throws Exception {
		Member host = fixtures.member();
		Map<String, Object> body = body(fixtures.place(), fixtures.category("FOOD"));
		body.put("title", "");

		create(host, body).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"))
			.andExpect(jsonPath("$.error.fieldErrors[0].field").value("title"));
		assertThat(this.jdbcTemplate.queryForObject("select count(*) from meeting", Long.class)).isZero();
	}

	/** Z는 UTC라는 뜻이다. 떼고 저장하면 한국 시각보다 9시간 이른 모임이 된다 */
	@Test
	void 집합_시각에_Z가_붙어_있으면_400_INVALID_REQUEST() throws Exception {
		Member host = fixtures.member();
		Map<String, Object> body = body(fixtures.place(), fixtures.category("FOOD"));
		body.put("meetAt", "2027-01-10T10:00:00Z");

		create(host, body).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("INVALID_REQUEST"));
		assertThat(this.jdbcTemplate.queryForObject("select count(*) from meeting", Long.class)).isZero();
	}

	@Test
	void 없는_장소면_404_PLACE_NOT_FOUND() throws Exception {
		Member host = fixtures.member();
		Map<String, Object> body = body(fixtures.place(), fixtures.category("FOOD"));
		body.put("placeId", Long.MAX_VALUE);

		create(host, body).andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error.code").value("PLACE_NOT_FOUND"));
	}

	@Test
	void 원본에서_사라져_숨긴_장소면_404_PLACE_NOT_FOUND() throws Exception {
		Member host = fixtures.member();
		Place place = fixtures.place();
		this.jdbcTemplate.update("update place set active = false where id = ?", place.getId());

		create(host, body(place, fixtures.category("FOOD"))).andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error.code").value("PLACE_NOT_FOUND"));
	}

	@Test
	void 없는_카테고리면_404_CATEGORY_NOT_FOUND() throws Exception {
		Member host = fixtures.member();
		Map<String, Object> body = body(fixtures.place(), fixtures.category("FOOD"));
		body.put("categoryId", Long.MAX_VALUE);

		create(host, body).andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error.code").value("CATEGORY_NOT_FOUND"));
	}

	@Test
	void 쓰지_않는_카테고리면_404_CATEGORY_NOT_FOUND() throws Exception {
		Member host = fixtures.member();
		// 카테고리는 시드 데이터라 테스트 뒤에 지워지지 않으므로, 잠시 끄고 반드시 다시 켠다
		this.jdbcTemplate.update("update category set active = false where code = 'ETC'");
		try {
			create(host, body(fixtures.place(), fixtures.category("ETC"))).andExpect(status().isNotFound())
				.andExpect(jsonPath("$.error.code").value("CATEGORY_NOT_FOUND"));
		}
		finally {
			this.jdbcTemplate.update("update category set active = true where code = 'ETC'");
		}
	}

	@Test
	void 신청_마감_시각이_이미_지났으면_400_APPLICATION_DEADLINE_PASSED() throws Exception {
		Member host = fixtures.member();
		Map<String, Object> body = body(fixtures.place(), fixtures.category("FOOD"));
		body.put("meetAt", LocalDateTime.of(2027, 1, 4, 11, 0).toString()); // 마감 = 09:00,
																			// 지금 10:00

		create(host, body).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("APPLICATION_DEADLINE_PASSED"));
	}

	@Test
	void 집합_날짜가_2개월_뒤_날짜를_넘으면_400_MEET_AT_TOO_FAR() throws Exception {
		Member host = fixtures.member();
		Map<String, Object> body = body(fixtures.place(), fixtures.category("FOOD"));
		body.put("meetAt", LocalDateTime.of(2027, 3, 5, 19, 0).toString()); // 오늘 1/4 +
																			// 2개월 = 3/4

		create(host, body).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("MEET_AT_TOO_FAR"));
	}

	@Test
	void 방장이_자기_모임의_참가_조건에_맞지_않으면_400_HOST_NOT_ELIGIBLE() throws Exception {
		Member host = fixtures.member((m) -> m.gender(Gender.MALE));
		Map<String, Object> body = body(fixtures.place(), fixtures.category("FOOD"));
		body.put("genderCondition", "FEMALE");

		create(host, body).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("HOST_NOT_ELIGIBLE"));
	}

	@Test
	void 참가_제한_중이면_개설도_막혀_403_MEMBER_RESTRICTED() throws Exception {
		Member host = fixtures.member();
		this.jdbcTemplate.update("update member set restricted_until = ? where id = ?", clock.now().plusDays(7),
				host.getId());

		create(host, body(fixtures.place(), fixtures.category("FOOD"))).andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.code").value("MEMBER_RESTRICTED"));
	}

	@Test
	void 개설_제한_중이면_403_CREATE_RESTRICTED() throws Exception {
		Member host = fixtures.member();
		this.jdbcTemplate.update("update member set create_restricted_until = ? where id = ?",
				clock.now().plusHours(24), host.getId());

		create(host, body(fixtures.place(), fixtures.category("FOOD"))).andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.code").value("CREATE_RESTRICTED"));
	}

	@Test
	void 영구_정지된_회원은_403_BANNED_MEMBER() throws Exception {
		Member host = fixtures.member();
		this.jdbcTemplate.update("update member set status = 'BANNED' where id = ?", host.getId());

		create(host, body(fixtures.place(), fixtures.category("FOOD"))).andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.code").value("BANNED_MEMBER"));
	}

	@Test
	void 탈퇴한_회원의_남은_토큰이면_401_UNAUTHORIZED() throws Exception {
		Member host = fixtures.member();
		this.jdbcTemplate.update("call withdraw_member(?, ?)", host.getId(), clock.now());

		create(host, body(fixtures.place(), fixtures.category("FOOD"))).andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
	}

	@Test
	void 진행_중인_모임이_이미_3개면_409_ACTIVE_MEETING_LIMIT() throws Exception {
		Member host = fixtures.member();
		fixtures.meeting(host);
		fixtures.meeting(host);
		fixtures.meeting(host);

		create(host, body(fixtures.place(), fixtures.category("FOOD"))).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("ACTIVE_MEETING_LIMIT"));
	}

	@Test
	void 체크인_마감이_지난_모임은_진행_중으로_세지_않아_새로_열_수_있다() throws Exception {
		Member host = fixtures.member();
		fixtures.meeting(host);
		fixtures.meeting(host);
		LocalDateTime pastMeetAt = clock.now().minusHours(2); // 체크인 마감 = 집합 40분 뒤 = 1시간
																// 20분 전
		fixtures.meeting(host,
				(m) -> m.meetAt(pastMeetAt)
					.cancelDeadlineAt(pastMeetAt.minusHours(2))
					.checkinStartAt(pastMeetAt.minusMinutes(20))
					.checkinEndAt(pastMeetAt.plusMinutes(40)));

		create(host, body(fixtures.place(), fixtures.category("FOOD"))).andExpect(status().isCreated());
	}

	@Test
	void 방장_연령대는_모임_날짜의_만_나이로_판정한다() throws Exception {
		// 오늘(1/4) 29세, 모임 날(1/10) 30세
		Member host = fixtures.member((m) -> m.birthDate(LocalDate.of(1997, 1, 8)));
		Map<String, Object> body = body(fixtures.place(), fixtures.category("FOOD"));
		body.put("ageBands", List.of("THIRTIES"));

		create(host, body).andExpect(status().isCreated());
	}

	@Test
	void 멱등키_헤더가_없으면_400_INVALID_IDEMPOTENCY_KEY() throws Exception {
		Member host = fixtures.member();

		createWithoutKey(host, body(fixtures.place(), fixtures.category("FOOD"))).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("INVALID_IDEMPOTENCY_KEY"));
	}

	@Test
	void 멱등키가_UUID_형식이_아니면_400_INVALID_IDEMPOTENCY_KEY() throws Exception {
		Member host = fixtures.member();

		create(host, body(fixtures.place(), fixtures.category("FOOD")), "not-a-uuid").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("INVALID_IDEMPOTENCY_KEY"));
		assertThat(this.jdbcTemplate.queryForObject("select count(*) from meeting where host_id = ?", Long.class,
				host.getId()))
			.isZero();
	}

	@Test
	void 같은_멱등키로_다시_요청하면_새로_만들지_않고_같은_모임을_돌려준다() throws Exception {
		Member host = fixtures.member();
		fixtures.meeting(host);
		fixtures.meeting(host);
		Map<String, Object> body = body(fixtures.place(), fixtures.category("FOOD"));
		String key = UUID.randomUUID().toString();
		long first = meetingIdOf(create(host, body, key).andExpect(status().isCreated()));

		// 이 모임으로 진행 중 3개가 찼지만, 재전송은 409가 아니라 처음 결과를 돌려받는다
		long retried = meetingIdOf(create(host, body, key.toUpperCase()).andExpect(status().isCreated()));

		assertThat(retried).isEqualTo(first);
		assertThat(this.jdbcTemplate.queryForObject("select count(*) from meeting where host_id = ?", Long.class,
				host.getId()))
			.isEqualTo(3);
	}

	@Test
	void 같은_멱등키로_내용을_바꿔_보내면_422_IDEMPOTENCY_KEY_REUSED이고_처음_모임만_그대로_남는다() throws Exception {
		Member host = fixtures.member();
		Map<String, Object> body = body(fixtures.place(), fixtures.category("FOOD"));
		String key = UUID.randomUUID().toString();
		long first = meetingIdOf(create(host, body, key).andExpect(status().isCreated()));
		body.put("title", "점심 모임");

		create(host, body, key).andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.error.code").value("IDEMPOTENCY_KEY_REUSED"));

		assertThat(this.jdbcTemplate.queryForList("select id, title from meeting where host_id = ?", host.getId()))
			.containsExactly(Map.of("id", first, "title", "저녁 모임"));
	}

	@Test
	void 진행_중_모임이_3개여도_내용을_바꾼_재전송은_409가_아니라_422다() throws Exception {
		Member host = fixtures.member();
		fixtures.meeting(host);
		fixtures.meeting(host);
		Map<String, Object> body = body(fixtures.place(), fixtures.category("FOOD"));
		String key = UUID.randomUUID().toString();
		create(host, body, key).andExpect(status().isCreated());
		body.put("description", "같이 점심 먹어요");

		create(host, body, key).andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.error.code").value("IDEMPOTENCY_KEY_REUSED"));
	}

	@Test
	void 같은_집합_시각에_진행_중인_모임이_있으면_장소가_달라도_409_HOST_SCHEDULE_CONFLICT() throws Exception {
		Member host = fixtures.member();
		Meeting existing = fixtures.meeting(host);
		Map<String, Object> body = body(fixtures.place(), fixtures.category("FOOD"));
		body.put("meetAt", existing.getMeetAt().toString());

		create(host, body).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("HOST_SCHEDULE_CONFLICT"));
	}

	/** 모든 검사를 통과하는 요청 본문. 테스트마다 필요한 칸만 바꾼다 */
	private static Map<String, Object> body(Place place, Category category) {
		Map<String, Object> body = new LinkedHashMap<>();
		body.put("placeId", place.getId());
		body.put("categoryId", category.getId());
		body.put("title", "저녁 모임");
		body.put("description", "같이 저녁 먹어요");
		body.put("meetAt", MEET_AT.toString());
		body.put("capacity", 4);
		body.put("joinType", "APPROVAL");
		body.put("genderCondition", "ANY");
		body.put("ageBands", List.of());
		body.put("deadlineHoursBefore", 2);
		body.put("checkinStartMinutesBefore", 20);
		body.put("checkinEndMinutesAfter", 40);
		body.put("kakaoMapUrl", null);
		return body;
	}

	/** 화면처럼 요청마다 새 멱등키를 붙여 보낸다 */
	private ResultActions create(Member host, Map<String, Object> body) throws Exception {
		return create(host, body, UUID.randomUUID().toString());
	}

	private ResultActions create(Member host, Map<String, Object> body, String idempotencyKey) throws Exception {
		return this.mockMvc.perform(post("/api/meetings").with(auth.as(host))
			.header("Idempotency-Key", idempotencyKey)
			.contentType(MediaType.APPLICATION_JSON)
			.content(json(body)));
	}

	private ResultActions createWithoutKey(Member host, Map<String, Object> body) throws Exception {
		return this.mockMvc.perform(
				post("/api/meetings").with(auth.as(host)).contentType(MediaType.APPLICATION_JSON).content(json(body)));
	}

	private static long meetingIdOf(ResultActions result) throws Exception {
		return ((Number) JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.data.meetingId"))
			.longValue();
	}

	private static String json(Map<String, Object> body) {
		return body.entrySet()
			.stream()
			.map((entry) -> "\"" + entry.getKey() + "\": " + jsonValue(entry.getValue()))
			.collect(Collectors.joining(", ", "{", "}"));
	}

	private static String jsonValue(Object value) {
		if (value == null || value instanceof Number) {
			return String.valueOf(value);
		}

		if (value instanceof Collection<?> values) {
			return values.stream().map(MeetingCreateApiTest::jsonValue).collect(Collectors.joining(", ", "[", "]"));
		}

		return "\"" + value + "\"";
	}

}
