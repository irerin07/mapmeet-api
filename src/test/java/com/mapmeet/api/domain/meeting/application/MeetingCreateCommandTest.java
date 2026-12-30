package com.mapmeet.api.domain.meeting.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.RecordComponent;
import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.stream.Stream;

import com.mapmeet.api.domain.meeting.domain.AgeBand;
import com.mapmeet.api.domain.meeting.domain.GenderCondition;
import com.mapmeet.api.domain.meeting.domain.JoinType;
import com.mapmeet.api.domain.meeting.domain.ParticipationCondition;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/** 같은 멱등키로 다시 온 개설 요청이 처음과 같은 내용인지 가리는 해시 */
class MeetingCreateCommandTest {

	private static final LocalDateTime MEET_AT = LocalDateTime.of(2027, 1, 10, 19, 0);

	private static final String URL = "https://kko.to/abc";

	private static final ParticipationCondition ANYONE = condition(GenderCondition.ANY);

	private static final MeetingCreateCommand ORIGINAL = command(1, 1, "저녁", "모임", MEET_AT, 4, JoinType.APPROVAL,
			ANYONE, 2, 20, 40, URL);

	@ParameterizedTest(name = "{0}")
	@MethodSource("changed")
	void 내용이_한_칸이라도_다르면_해시가_다르다(String field, MeetingCreateCommand changed) {
		assertThat(changed.contentHash()).isNotEqualTo(ORIGINAL.contentHash());
	}

	static Stream<Arguments> changed() {
		return Stream.of(
				Arguments.of("장소", command(2, 1, "저녁", "모임", MEET_AT, 4, JoinType.APPROVAL, ANYONE, 2, 20, 40, URL)),
				Arguments.of("카테고리", command(1, 2, "저녁", "모임", MEET_AT, 4, JoinType.APPROVAL, ANYONE, 2, 20, 40, URL)),
				Arguments.of("제목", command(1, 1, "점심", "모임", MEET_AT, 4, JoinType.APPROVAL, ANYONE, 2, 20, 40, URL)),
				Arguments.of("설명", command(1, 1, "저녁", "식사", MEET_AT, 4, JoinType.APPROVAL, ANYONE, 2, 20, 40, URL)),
				Arguments.of("제목과 설명의 경계",
						command(1, 1, "저녁모", "임", MEET_AT, 4, JoinType.APPROVAL, ANYONE, 2, 20, 40, URL)),
				Arguments.of("집합 시각",
						command(1, 1, "저녁", "모임", MEET_AT.plusMinutes(10), 4, JoinType.APPROVAL, ANYONE, 2, 20, 40,
								URL)),
				Arguments.of("정원", command(1, 1, "저녁", "모임", MEET_AT, 5, JoinType.APPROVAL, ANYONE, 2, 20, 40, URL)),
				Arguments.of("정원 제한 없음",
						command(1, 1, "저녁", "모임", MEET_AT, null, JoinType.APPROVAL, ANYONE, 2, 20, 40, URL)),
				Arguments.of("참가 방식", command(1, 1, "저녁", "모임", MEET_AT, 4, JoinType.INSTANT, ANYONE, 2, 20, 40, URL)),
				Arguments.of("성별 조건",
						command(1, 1, "저녁", "모임", MEET_AT, 4, JoinType.APPROVAL, condition(GenderCondition.MALE), 2, 20,
								40, URL)),
				Arguments.of("연령대",
						command(1, 1, "저녁", "모임", MEET_AT, 4, JoinType.APPROVAL,
								condition(GenderCondition.ANY, AgeBand.THIRTIES), 2, 20, 40, URL)),
				Arguments.of("신청 마감", command(1, 1, "저녁", "모임", MEET_AT, 4, JoinType.APPROVAL, ANYONE, 3, 20, 40, URL)),
				Arguments.of("체크인 시작",
						command(1, 1, "저녁", "모임", MEET_AT, 4, JoinType.APPROVAL, ANYONE, 2, 30, 40, URL)),
				Arguments.of("체크인 끝", command(1, 1, "저녁", "모임", MEET_AT, 4, JoinType.APPROVAL, ANYONE, 2, 20, 50, URL)),
				Arguments.of("카카오맵 링크",
						command(1, 1, "저녁", "모임", MEET_AT, 4, JoinType.APPROVAL, ANYONE, 2, 20, 40, null)));
	}

	@Test
	void 연령대_순서와_멱등키만_다르면_해시가_같다() {
		MeetingCreateCommand first = withAgeBandsAndKey("key-1", AgeBand.TWENTIES, AgeBand.THIRTIES);
		MeetingCreateCommand second = withAgeBandsAndKey("key-2", AgeBand.THIRTIES, AgeBand.TWENTIES);

		assertThat(second.contentHash()).isEqualTo(first.contentHash());
	}

	/**
	 * 칸을 더하고 contentHash()에 넣지 않으면 그 칸만 바꾼 요청이 같은 내용으로 보인다. 깨지면 해시와 changed()에 새 칸을 넣고 이
	 * 목록을 고친다
	 */
	@Test
	void 입력_칸이_바뀌면_해시에_넣을지_다시_확인한다() {
		assertThat(MeetingCreateCommand.class.getRecordComponents()).extracting(RecordComponent::getName)
			.containsExactlyInAnyOrder("hostId", "placeId", "categoryId", "title", "description", "meetAt", "capacity",
					"joinType", "condition", "deadlineHoursBefore", "checkinStartMinutesBefore",
					"checkinEndMinutesAfter", "kakaoMapUrl", "createRequestKey");
		assertThat(ParticipationCondition.class.getRecordComponents()).extracting(RecordComponent::getName)
			.containsExactlyInAnyOrder("genderCondition", "ageBands");
	}

	private static MeetingCreateCommand withAgeBandsAndKey(String key, AgeBand... ageBands) {
		return new MeetingCreateCommand(1, 1, 1, "저녁", "모임", MEET_AT, 4, JoinType.APPROVAL,
				condition(GenderCondition.ANY, ageBands), 2, 20, 40, URL, key);
	}

	private static ParticipationCondition condition(GenderCondition gender, AgeBand... ageBands) {
		return new ParticipationCondition(gender, new LinkedHashSet<>(List.of(ageBands)));
	}

	private static MeetingCreateCommand command(long placeId, long categoryId, String title, String description,
			LocalDateTime meetAt, Integer capacity, JoinType joinType, ParticipationCondition condition,
			int deadlineHoursBefore, int checkinStartMinutesBefore, int checkinEndMinutesAfter, String kakaoMapUrl) {
		return new MeetingCreateCommand(1, placeId, categoryId, title, description, meetAt, capacity, joinType,
				condition, deadlineHoursBefore, checkinStartMinutesBefore, checkinEndMinutesAfter, kakaoMapUrl, "key");
	}

}
