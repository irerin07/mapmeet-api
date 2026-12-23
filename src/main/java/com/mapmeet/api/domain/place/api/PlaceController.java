package com.mapmeet.api.domain.place.api;

import java.util.List;

import com.mapmeet.api.domain.place.application.PlaceSearchService;
import com.mapmeet.api.global.paging.Paging;
import com.mapmeet.api.global.response.ApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 장소 검색. 로그인한 회원만 */
@RestController
@RequiredArgsConstructor
public class PlaceController {

	private final PlaceSearchService placeSearchService;

	/** 지도에 보이는 영역 안에서 이름으로 찾는다. 지도 중심에서 가까운 순 */
	@GetMapping("/api/places")
	public ApiResponse<List<PlaceSearchResponse>> search(@Valid @ModelAttribute PlaceKeywordRequest keyword,
			@Valid @ModelAttribute MapAreaRequest area,
			@RequestParam(defaultValue = Paging.DEFAULT_PAGE) @Min(value = Paging.FIRST_PAGE,
					message = Paging.PAGE_MESSAGE) int page,
			@RequestParam(defaultValue = Paging.DEFAULT_SIZE) @Min(value = 1, message = Paging.SIZE_MESSAGE) @Max(
					value = Paging.MAX_SIZE, message = Paging.SIZE_MESSAGE) int size) {
		return ApiResponse.paged(this.placeSearchService.search(area.toMapArea(), keyword.toPlaceKeyword(), page, size)
			.map(PlaceSearchResponse::from));
	}

}
