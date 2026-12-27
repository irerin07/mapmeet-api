package com.mapmeet.api.domain.meeting.domain;

/** 시군구 하나의 카테고리 하나에 있는 모임 수 (조회 결과 모양) */
public interface DistrictCategoryCountRow {

	String getDistrictCode();

	String getProvinceName();

	String getDistrictName();

	String getCategoryCode();

	String getCategoryName();

	Long getMeetingCount();

}
