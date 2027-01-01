package com.mapmeet.api.domain.meeting.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import java.util.Set;
import java.util.stream.Collectors;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** 모임 개설 요청의 입력 형식. 지금 시각이 필요한 규칙(신청 마감, 2개월)은 도메인에서 검사한다 */
class MeetingCreateRequestTest {

	private static ValidatorFactory factory;

	private static Validator validator;

	@BeforeAll
	static void setUp() {
		factory = Validation.buildDefaultValidatorFactory();
		validator = factory.getValidator();
	}

	@AfterAll
	static void tearDown() {
		factory.close();
	}

	@Test
	void 기본_요청은_통과한다() {
		assertThat(violatedFields(new MeetingCreateRequestDraft())).isEmpty();
	}

	@Test
	void 제목은_30자까지_쓸_수_있다() {
		MeetingCreateRequestDraft draft = new MeetingCreateRequestDraft();
		draft.title = "가".repeat(30);

		assertThat(violatedFields(draft)).isEmpty();
	}

	@ParameterizedTest
	@ValueSource(strings = { "", "   " })
	void 제목이_비어_있으면_거부한다(String title) {
		MeetingCreateRequestDraft draft = new MeetingCreateRequestDraft();
		draft.title = title;

		assertThat(violatedFields(draft)).containsExactly("title");
	}

	@Test
	void 제목이_31자면_거부한다() {
		MeetingCreateRequestDraft draft = new MeetingCreateRequestDraft();
		draft.title = "가".repeat(31);

		assertThat(violatedFields(draft)).containsExactly("title");
	}

	@Test
	void 설명은_2000자까지_쓸_수_있다() {
		MeetingCreateRequestDraft draft = new MeetingCreateRequestDraft();
		draft.description = "가".repeat(2000);

		assertThat(violatedFields(draft)).isEmpty();
	}

	@ParameterizedTest
	@ValueSource(strings = { "", "   " })
	void 설명이_비어_있으면_거부한다(String description) {
		MeetingCreateRequestDraft draft = new MeetingCreateRequestDraft();
		draft.description = description;

		assertThat(violatedFields(draft)).containsExactly("description");
	}

	@Test
	void 설명이_2001자면_거부한다() {
		MeetingCreateRequestDraft draft = new MeetingCreateRequestDraft();
		draft.description = "가".repeat(2001);

		assertThat(violatedFields(draft)).containsExactly("description");
	}

	@ParameterizedTest
	@ValueSource(ints = { 2, 999 })
	void 정원은_2명부터_999명까지_정할_수_있다(int capacity) {
		MeetingCreateRequestDraft draft = new MeetingCreateRequestDraft();
		draft.capacity = capacity;

		assertThat(violatedFields(draft)).isEmpty();
	}

	@Test
	void 정원을_비우면_제한_없음이다() {
		MeetingCreateRequestDraft draft = new MeetingCreateRequestDraft();
		draft.capacity = null;

		assertThat(violatedFields(draft)).isEmpty();
	}

	@ParameterizedTest
	@ValueSource(ints = { 1, 1000 })
	void 정원이_2명_미만이거나_999명을_넘으면_거부한다(int capacity) {
		MeetingCreateRequestDraft draft = new MeetingCreateRequestDraft();
		draft.capacity = capacity;

		assertThat(violatedFields(draft)).containsExactly("capacity");
	}

	@ParameterizedTest
	@ValueSource(ints = { 1, 24 })
	void 신청_마감은_집합_1시간_전부터_24시간_전까지_정할_수_있다(int hours) {
		MeetingCreateRequestDraft draft = new MeetingCreateRequestDraft();
		draft.deadlineHoursBefore = hours;

		assertThat(violatedFields(draft)).isEmpty();
	}

	@ParameterizedTest
	@ValueSource(ints = { 0, 25 })
	void 신청_마감이_1시간_전보다_늦거나_24시간_전보다_이르면_거부한다(int hours) {
		MeetingCreateRequestDraft draft = new MeetingCreateRequestDraft();
		draft.deadlineHoursBefore = hours;

		assertThat(violatedFields(draft)).containsExactly("deadlineHoursBefore");
	}

	@Test
	void 신청_마감을_정하지_않으면_거부한다() {
		MeetingCreateRequestDraft draft = new MeetingCreateRequestDraft();
		draft.deadlineHoursBefore = null;

		assertThat(violatedFields(draft)).containsExactly("deadlineHoursBefore");
	}

	@ParameterizedTest
	@ValueSource(ints = { 0, 10, 60 })
	void 체크인_시작은_집합_0분_전부터_60분_전까지_10분_단위로_정한다(int minutes) {
		MeetingCreateRequestDraft draft = new MeetingCreateRequestDraft();
		draft.checkinStartMinutesBefore = minutes;

		assertThat(violatedFields(draft)).isEmpty();
	}

	@ParameterizedTest
	@ValueSource(ints = { -10, 5, 70 })
	void 체크인_시작이_범위_밖이거나_10분_단위가_아니면_거부한다(int minutes) {
		MeetingCreateRequestDraft draft = new MeetingCreateRequestDraft();
		draft.checkinStartMinutesBefore = minutes;

		assertThat(violatedFields(draft)).containsExactly("checkinStartMinutesBefore");
	}

	@ParameterizedTest
	@ValueSource(ints = { 10, 60 })
	void 체크인_끝은_집합_10분_뒤부터_60분_뒤까지_10분_단위로_정한다(int minutes) {
		MeetingCreateRequestDraft draft = new MeetingCreateRequestDraft();
		draft.checkinEndMinutesAfter = minutes;

		assertThat(violatedFields(draft)).isEmpty();
	}

	@ParameterizedTest
	@ValueSource(ints = { 0, 15, 70 })
	void 체크인_끝이_범위_밖이거나_10분_단위가_아니면_거부한다(int minutes) {
		MeetingCreateRequestDraft draft = new MeetingCreateRequestDraft();
		draft.checkinEndMinutesAfter = minutes;

		assertThat(violatedFields(draft)).containsExactly("checkinEndMinutesAfter");
	}

	@Test
	void 체크인_시간을_정하지_않으면_거부한다() {
		MeetingCreateRequestDraft draft = new MeetingCreateRequestDraft();
		draft.checkinStartMinutesBefore = null;
		draft.checkinEndMinutesAfter = null;

		assertThat(violatedFields(draft)).containsExactlyInAnyOrder("checkinStartMinutesBefore",
				"checkinEndMinutesAfter");
	}

	@ParameterizedTest
	@ValueSource(strings = { "https://place.map.kakao.com/12345678", "https://kko.to/AbCdEf" })
	void 카카오맵_링크는_카카오맵_주소면_통과한다(String url) {
		MeetingCreateRequestDraft draft = new MeetingCreateRequestDraft();
		draft.kakaoMapUrl = url;

		assertThat(violatedFields(draft)).isEmpty();
	}

	@Test
	void 카카오맵_링크는_비워도_된다() {
		MeetingCreateRequestDraft draft = new MeetingCreateRequestDraft();
		draft.kakaoMapUrl = null;

		assertThat(violatedFields(draft)).isEmpty();
	}

	@ParameterizedTest
	@ValueSource(strings = { "http://place.map.kakao.com/1", "https://naver.me/abc",
			"https://evil.example/https://kko.to/a", "https://kko.to/" })
	void 카카오맵_주소가_아니면_거부한다(String url) {
		MeetingCreateRequestDraft draft = new MeetingCreateRequestDraft();
		draft.kakaoMapUrl = url;

		assertThat(violatedFields(draft)).containsExactly("kakaoMapUrl");
	}

	@ParameterizedTest
	@ValueSource(strings = { "2027-01-10T19:00", "2027-01-10T19:50" })
	void 집합_시각은_10분_단위면_통과한다(String meetAt) {
		MeetingCreateRequestDraft draft = new MeetingCreateRequestDraft();
		draft.meetAt = LocalDateTime.parse(meetAt);

		assertThat(violatedFields(draft)).isEmpty();
	}

	@ParameterizedTest
	@ValueSource(strings = { "2027-01-10T19:07", "2027-01-10T19:10:30", "2027-01-10T19:10:00.001" })
	void 집합_시각이_10분_단위가_아니거나_초가_있으면_거부한다(String meetAt) {
		MeetingCreateRequestDraft draft = new MeetingCreateRequestDraft();
		draft.meetAt = LocalDateTime.parse(meetAt);

		assertThat(violatedFields(draft)).containsExactly("meetAt");
	}

	@ParameterizedTest
	@ValueSource(strings = { "2000-01-01T00:00", "2099-12-31T23:50" })
	void 집합_시각의_연도가_2000년부터_2099년까지면_통과한다(String meetAt) {
		MeetingCreateRequestDraft draft = new MeetingCreateRequestDraft();
		draft.meetAt = LocalDateTime.parse(meetAt);

		assertThat(violatedFields(draft)).isEmpty();
	}

	@ParameterizedTest
	@ValueSource(
			strings = { "1999-12-31T23:50", "2100-01-01T00:00", "-999999999-01-01T00:00", "+999999999-12-31T23:50" })
	void 집합_시각의_연도가_2000년보다_앞이거나_2099년보다_뒤면_거부한다(String meetAt) {
		MeetingCreateRequestDraft draft = new MeetingCreateRequestDraft();
		draft.meetAt = LocalDateTime.parse(meetAt);

		assertThat(violatedFields(draft)).containsExactly("meetAt");
	}

	@Test
	void 카카오맵_링크가_500자를_넘으면_거부한다() {
		MeetingCreateRequestDraft draft = new MeetingCreateRequestDraft();
		draft.kakaoMapUrl = "https://kko.to/" + "a".repeat(486);

		assertThat(violatedFields(draft)).containsExactly("kakaoMapUrl");
	}

	@Test
	void 장소_카테고리_집합_시각_참가_방식_성별_조건이_없으면_거부한다() {
		MeetingCreateRequestDraft draft = new MeetingCreateRequestDraft();
		draft.placeId = null;
		draft.categoryId = null;
		draft.meetAt = null;
		draft.joinType = null;
		draft.genderCondition = null;

		assertThat(violatedFields(draft)).containsExactlyInAnyOrder("placeId", "categoryId", "meetAt", "joinType",
				"genderCondition");
	}

	@Test
	void 연령대를_비운_개설과_수정은_연령_무관_조건이_된다() {
		MeetingCreateRequestDraft draft = new MeetingCreateRequestDraft();
		draft.ageBands = null;

		MeetingCreateRequest request = draft.build();

		assertThat(request.toCommand(1L, "key").condition().ageBands()).isEmpty();
		assertThat(request.toEditCommand(1L, 1L).condition().ageBands()).isEmpty();
	}

	private static Set<String> violatedFields(MeetingCreateRequestDraft draft) {
		return validator.validate(draft.build())
			.stream()
			.map((violation) -> violation.getPropertyPath().toString())
			.collect(Collectors.toSet());
	}

}
