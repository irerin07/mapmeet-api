package com.mapmeet.api.domain.meeting.api;

import java.util.List;

import com.mapmeet.api.domain.meeting.domain.DistrictMeetingCount;

/** 비회원이 보는 시군구 하나의 모임 수. 새 구는 위치가 모임 장소에서 나오므로 위치를 넣지 않는다 */
public record DistrictMeetingCountResponse(String districtCode, String provinceName, String name, long meetingCount,
		List<CategoryMeetingCountResponse> categories) {

	static DistrictMeetingCountResponse from(DistrictMeetingCount count) {
		return new DistrictMeetingCountResponse(count.districtCode(), count.provinceName(), count.name(),
				count.meetingCount(), count.categories().stream().map(CategoryMeetingCountResponse::from).toList());
	}

}
