package com.mapmeet.api.domain.member.domain;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 가입 동의 항목. 약관 문구를 바꾸면 version을 올린다 (새로 가입하는 회원부터 새 버전으로 기록된다).
 */
public enum AgreementType {

	/** 이용약관 */
	TERMS_OF_SERVICE(true, "1.0"),
	/** 개인정보 수집·이용 (실명·성별·생년월일·CI 해시·이메일) */
	PRIVACY_COLLECTION(true, "1.0"),
	/** 제재 이력이 있으면 탈퇴 후 1년(영구 정지 5년) CI 해시 보관 (재가입 제한) */
	CI_RETENTION(true, "1.0"),
	/** 위치정보 이용약관 (QR 체크인 위치 확인) */
	LOCATION_SERVICE(true, "1.0"),
	/** 마케팅 정보 수신 (선택) */
	MARKETING(false, "1.0");

	private final boolean required;

	private final String version;

	AgreementType(boolean required, String version) {
		this.required = required;
		this.version = version;
	}

	public boolean required() {
		return this.required;
	}

	public String version() {
		return this.version;
	}

	public static Set<AgreementType> requiredTypes() {
		return Arrays.stream(values()).filter(AgreementType::required).collect(Collectors.toSet());
	}

}
