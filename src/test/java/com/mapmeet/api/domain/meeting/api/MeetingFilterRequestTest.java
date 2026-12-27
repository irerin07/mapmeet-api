package com.mapmeet.api.domain.meeting.api;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import com.mapmeet.api.domain.meeting.domain.MeetingFilter;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** 필터 요청의 입력 규칙과 기본값 */
class MeetingFilterRequestTest {

	private static final LocalDate JAN_8 = LocalDate.of(2027, 1, 8);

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
	void 종료일이_시작일보다_빠르면_거부하고_같은_날은_통과한다() {
		assertThat(violatedFields(period(JAN_8, JAN_8.minusDays(1)))).containsExactly("period");
		assertThat(violatedFields(period(JAN_8, JAN_8))).isEmpty();
	}

	@Test
	void 시작일과_종료일은_한쪽만_보내거나_모두_빼도_통과한다() {
		assertThat(violatedFields(period(JAN_8, null))).isEmpty();
		assertThat(violatedFields(period(null, JAN_8))).isEmpty();
		assertThat(violatedFields(period(null, null))).isEmpty();
	}

	/** DB가 다룰 수 없는 먼 날짜가 저장소까지 가면 500이 된다 */
	@Test
	void 날짜는_2000년부터_2099년까지_받는다() {
		assertThat(violatedFields(period(LocalDate.of(2000, 1, 1), LocalDate.of(2099, 12, 31)))).isEmpty();
		assertThat(violatedFields(period(LocalDate.of(1999, 12, 31), null))).containsExactly("period");
		assertThat(violatedFields(period(null, LocalDate.of(2100, 1, 1)))).containsExactly("period");
	}

	@Test
	void 아무것도_보내지_않으면_신청_가능한_모임만_거르지_않고_본다() {
		assertThat(new MeetingFilterRequest(null, null, null, null).toFilter()).isEqualTo(MeetingFilter.viewing(true));
	}

	@Test
	void 보낸_값이_필터에_담기고_빈_카테고리는_무시한다() {
		MeetingFilterRequest request = new MeetingFilterRequest(false, Arrays.asList(1L, null, 2L, 1L), JAN_8,
				JAN_8.plusDays(2));

		assertThat(request.toFilter()).isEqualTo(new MeetingFilter(false, Set.of(1L, 2L), JAN_8, JAN_8.plusDays(2)));
	}

	private static MeetingFilterRequest period(LocalDate from, LocalDate to) {
		return new MeetingFilterRequest(true, List.of(), from, to);
	}

	private static Set<String> violatedFields(MeetingFilterRequest request) {
		return validator.validate(request)
			.stream()
			.map((violation) -> violation.getPropertyPath().toString())
			.collect(Collectors.toSet());
	}

}
