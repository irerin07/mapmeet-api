package com.mapmeet.api.domain.meeting.api;

import java.util.List;

import com.mapmeet.api.domain.meeting.application.MeetingCountService;
import com.mapmeet.api.global.response.ApiResponse;
import lombok.RequiredArgsConstructor;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** 비회원이 보는 모임 수. 로그인 없이 부르므로 장소·일시·위치·방장 정보를 넣지 않는다 */
@RestController
@RequiredArgsConstructor
public class MeetingCountController {

	private final MeetingCountService meetingCountService;

	/** 시군구마다 신청 가능한 모임 수와 카테고리별 내역. 전국을 한 번에 준다 */
	@GetMapping("/api/meeting-counts")
	public ApiResponse<List<DistrictMeetingCountResponse>> meetingCounts() {
		return ApiResponse.of(this.meetingCountService.countApplicableByDistrict()
			.stream()
			.map(DistrictMeetingCountResponse::from)
			.toList());
	}

}
