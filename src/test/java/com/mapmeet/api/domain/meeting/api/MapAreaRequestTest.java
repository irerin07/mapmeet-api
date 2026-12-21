package com.mapmeet.api.domain.meeting.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Set;
import java.util.stream.Collectors;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** 지도 영역(남서쪽·북동쪽 꼭짓점)의 입력 형식 */
class MapAreaRequestTest {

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
	void 남서쪽이_북동쪽보다_작은_영역은_통과한다() {
		assertThat(violatedFields(new MapAreaRequest(37.55, 126.97, 37.58, 127.00))).isEmpty();
	}

	@Test
	void 남서쪽_위도가_북동쪽보다_크거나_같으면_거부한다() {
		assertThat(violatedFields(new MapAreaRequest(37.58, 126.97, 37.55, 127.00))).containsExactly("area");
		assertThat(violatedFields(new MapAreaRequest(37.55, 126.97, 37.55, 127.00))).containsExactly("area");
	}

	@Test
	void 남서쪽_경도가_북동쪽보다_크거나_같으면_거부한다() {
		assertThat(violatedFields(new MapAreaRequest(37.55, 127.00, 37.58, 126.97))).containsExactly("area");
		assertThat(violatedFields(new MapAreaRequest(37.55, 127.00, 37.58, 127.00))).containsExactly("area");
	}

	@Test
	void 꼭짓점이_빠지면_거부한다() {
		assertThat(violatedFields(new MapAreaRequest(null, 126.97, 37.58, 127.00))).containsExactly("swLat");
	}

	@Test
	void 위도는_마이너스_90부터_90까지_경도는_마이너스_180부터_180까지다() {
		assertThat(violatedFields(new MapAreaRequest(-90.0, -180.0, 90.0, 180.0))).isEmpty();
		assertThat(violatedFields(new MapAreaRequest(-90.1, 126.97, 37.58, 127.00))).containsExactly("swLat");
		assertThat(violatedFields(new MapAreaRequest(37.55, 126.97, 37.58, 180.1))).containsExactly("neLng");
	}

	private static Set<String> violatedFields(MapAreaRequest request) {
		return validator.validate(request)
			.stream()
			.map((violation) -> violation.getPropertyPath().toString())
			.collect(Collectors.toSet());
	}

}
