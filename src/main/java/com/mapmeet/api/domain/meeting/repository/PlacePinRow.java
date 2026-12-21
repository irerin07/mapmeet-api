package com.mapmeet.api.domain.meeting.repository;

/** 지도 핀 하나: 장소와 그 장소에서 보이는 모임 수 */
public interface PlacePinRow {

	Long getPlaceId();

	String getName();

	Double getLatitude();

	Double getLongitude();

	Long getMeetingCount();

}
