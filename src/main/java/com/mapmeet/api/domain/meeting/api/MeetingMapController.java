package com.mapmeet.api.domain.meeting.api;

import java.util.List;

import com.mapmeet.api.domain.meeting.application.MeetingMapService;
import com.mapmeet.api.domain.place.api.MapAreaRequest;
import com.mapmeet.api.global.paging.Paging;
import com.mapmeet.api.global.response.ApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 지도에서 모임 찾기. 로그인한 회원만 (비회원은 지역별 모임 수만 본다). 네 API가 같은 보기·필터를 받아 숫자가 서로 맞는다 */
@RestController
@RequiredArgsConstructor
public class MeetingMapController {

	private final MeetingMapService meetingMapService;

	/** 확대한 지도의 장소별 핀 */
	@GetMapping("/api/map/places")
	public ApiResponse<List<PlacePinResponse>> placePins(@Valid @ModelAttribute MapAreaRequest area,
			@Valid @ModelAttribute MeetingFilterRequest filter) {
		return ApiResponse.of(this.meetingMapService.findPlacePins(area.toMapArea(), filter.toFilter())
			.stream()
			.map(PlacePinResponse::from)
			.toList());
	}

	/** 축소한 지도의 시군구 묶음. 전국을 한 번에 준다 */
	@GetMapping("/api/map/regions")
	public ApiResponse<List<RegionPinResponse>> regionPins(@Valid @ModelAttribute MeetingFilterRequest filter) {
		return ApiResponse.of(this.meetingMapService.findRegionPins(filter.toFilter())
			.stream()
			.map(RegionPinResponse::from)
			.toList());
	}

	/** 넓게 축소한 지도의 시도 묶음. 전국을 한 번에 준다. 언제 시도 묶음으로 바꿀지(폭 1.5도부터)는 화면이 정한다 */
	@GetMapping("/api/map/provinces")
	public ApiResponse<List<ProvincePinResponse>> provincePins(@Valid @ModelAttribute MeetingFilterRequest filter) {
		return ApiResponse.of(this.meetingMapService.findProvincePins(filter.toFilter())
			.stream()
			.map(ProvincePinResponse::from)
			.toList());
	}

	/** 핀을 눌렀을 때 그 장소의 모임 목록. 집합 시각 순 */
	@GetMapping("/api/places/{placeId}/meetings")
	public ApiResponse<List<PlaceMeetingResponse>> placeMeetings(@PathVariable long placeId,
			@Valid @ModelAttribute MeetingFilterRequest filter,
			@RequestParam(defaultValue = Paging.DEFAULT_PAGE) @Min(value = Paging.FIRST_PAGE,
					message = Paging.PAGE_MESSAGE) int page,
			@RequestParam(defaultValue = Paging.DEFAULT_SIZE) @Min(value = 1, message = Paging.SIZE_MESSAGE) @Max(
					value = Paging.MAX_SIZE, message = Paging.SIZE_MESSAGE) int size) {
		return ApiResponse.paged(this.meetingMapService.findPlaceMeetings(placeId, filter.toFilter(), page, size)
			.map(PlaceMeetingResponse::from));
	}

}
