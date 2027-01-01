package com.mapmeet.api.domain.meeting.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Set;
import java.util.function.Consumer;

import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.global.common.Gender;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import org.springframework.test.util.ReflectionTestUtils;

/** 모임이 참가 신청과 승인을 받을 수 있는지. 신청 마감 시각의 경계값은 MeetingTest가 맡는다 */
class MeetingApplicationTest {

	private static final LocalDateTime MEET_AT = LocalDateTime.of(2027, 1, 10, 19, 0);

	@ParameterizedTest
	@CsvSource({ "RECRUITING, true", "FULL, true", "ENDED, false", "CANCELED, false" })
	void 모집중이거나_마감된_모임만_진행_중이다(MeetingStatus status, boolean active) {
		Meeting meeting = meeting();
		ReflectionTestUtils.setField(meeting, "status", status);

		assertThat(meeting.isActive()).isEqualTo(active);
	}

	/** 모임 날짜(1월 10일)에 만 30세가 되는지로 갈린다. 신청하는 날의 나이가 아니다 */
	@ParameterizedTest
	@CsvSource({ "FEMALE, 1997-01-10, true", "FEMALE, 1997-01-11, false", "MALE, 1997-01-10, false" })
	void 성별과_모임_날짜_기준_만_나이가_조건에_맞는_회원만_받는다(Gender gender, LocalDate birthDate, boolean accepted) {
		Meeting meeting = meeting(
				(builder) -> builder.genderCondition(GenderCondition.FEMALE).ageBands(Set.of(AgeBand.THIRTIES)));
		Member member = Member.builder().gender(gender).birthDate(birthDate).build();

		assertThat(meeting.accepts(member)).isEqualTo(accepted);
	}

	@ParameterizedTest
	@ValueSource(strings = { "2007-01-10", "1997-01-10", "1947-01-10" })
	void 연령대_조건을_비운_모임은_나이와_상관없이_받는다(LocalDate birthDate) {
		Meeting meeting = meeting((builder) -> builder.ageBands(Set.of()));
		Member member = Member.builder().gender(Gender.FEMALE).birthDate(birthDate).build();

		assertThat(meeting.accepts(member)).isTrue();
	}

	private static Meeting meeting() {
		return meeting((builder) -> {
		});
	}

	private static Meeting meeting(Consumer<Meeting.MeetingBuilder> custom) {
		Meeting.MeetingBuilder builder = Meeting.builder()
			.title("저녁 모임")
			.description("같이 저녁 먹어요")
			.meetAt(MEET_AT)
			.capacity(4)
			.cancelDeadlineAt(MEET_AT.minusHours(2))
			.checkinStartAt(MEET_AT.minusMinutes(20))
			.checkinEndAt(MEET_AT.plusMinutes(40));
		custom.accept(builder);

		return builder.build();
	}

}
