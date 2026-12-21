package com.mapmeet.api.domain.meeting.domain;

/** 축소한 지도의 시군구 묶음 하나 (조회 결과 모양) */
public interface RegionPinRow {

	String getDistrictCode();

	String getProvinceName();

	String getName();

	Double getLatitude();

	Double getLongitude();

	Long getMeetingCount();

}
