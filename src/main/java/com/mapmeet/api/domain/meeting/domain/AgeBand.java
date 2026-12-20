package com.mapmeet.api.domain.meeting.domain;

import java.util.Arrays;
import java.util.Optional;

/** 모임 연령대 조건 (만 나이). DB SET 값이 숫자로 시작해서 코드 값을 따로 둔다 */
public enum AgeBand {

	TWENTIES("20S"), THIRTIES("30S"), FORTIES("40S"), FIFTY_PLUS("50_PLUS");

	private final String code;

	AgeBand(String code) {
		this.code = code;
	}

	public String code() {
		return code;
	}

	/** 만 나이가 속한 연령대. 20세 미만은 어느 연령대에도 들지 않는다 */
	public static Optional<AgeBand> ofAge(int age) {
		if (age < 20) {
			return Optional.empty();
		}

		if (age >= 50) {
			return Optional.of(FIFTY_PLUS);
		}

		return Optional.of(values()[age / 10 - 2]);
	}

	public static AgeBand fromCode(String code) {
		return Arrays.stream(values())
			.filter(band -> band.code.equals(code))
			.findFirst()
			.orElseThrow(() -> new IllegalArgumentException("알 수 없는 연령대: " + code));
	}

}
