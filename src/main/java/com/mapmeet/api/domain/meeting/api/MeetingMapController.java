package com.mapmeet.api.domain.meeting.api;

import java.util.List;

import com.mapmeet.api.domain.meeting.application.MeetingMapService;
import com.mapmeet.api.global.response.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 지도에서 모임 찾기. 로그인한 회원만 (비회원은 지역별 모임 수만 본다) */
@RestController
@RequiredArgsConstructor
public class MeetingMapController {

	private final MeetingMapService meetingMapService;

	/** 확대한 지도의 장소별 핀. applicableOnly(기본 true)면 신청할 수 있는 모임만 센다 */
	@GetMapping("/api/map/places")
	public ApiResponse<List<PlacePinResponse>> placePins(@Valid @ModelAttribute MapAreaRequest area,
			@RequestParam(defaultValue = "true") boolean applicableOnly) {
		return ApiResponse.of(this.meetingMapService.findPlacePins(area.toMapArea(), applicableOnly)
			.stream()
			.map(PlacePinResponse::from)
			.toList());
	}

}
