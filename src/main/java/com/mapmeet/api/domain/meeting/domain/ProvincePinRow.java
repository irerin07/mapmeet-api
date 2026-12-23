package com.mapmeet.api.domain.meeting.domain;

/** 넓게 축소한 지도의 시도 묶음 하나 (조회 결과 모양) */
public interface ProvincePinRow {

	String getProvinceCode();

	String getName();

	String getShortName();

	Double getLatitude();

	Double getLongitude();

	Long getMeetingCount();

}
