package com.mapmeet.api.domain.meeting.domain;

import java.util.Arrays;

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

	public static AgeBand fromCode(String code) {
		return Arrays.stream(values())
			.filter(band -> band.code.equals(code))
			.findFirst()
			.orElseThrow(() -> new IllegalArgumentException("알 수 없는 연령대: " + code));
	}

}
