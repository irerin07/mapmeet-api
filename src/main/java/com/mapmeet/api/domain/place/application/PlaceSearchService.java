package com.mapmeet.api.domain.place.application;

import com.mapmeet.api.domain.place.domain.MapArea;
import com.mapmeet.api.domain.place.domain.Place;
import com.mapmeet.api.domain.place.domain.PlaceKeyword;
import com.mapmeet.api.domain.place.repository.PlaceQueryRepository;
import com.mapmeet.api.global.error.ApiException;
import com.mapmeet.api.global.error.ErrorCode;
import com.mapmeet.api.global.paging.PagedResult;
import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 모임을 열 장소 찾기 */
@Service
@RequiredArgsConstructor
public class PlaceSearchService {

	private final PlaceQueryRepository placeQueryRepository;

	/**
	 * 지도 영역 안에서 이름에 검색어가 들어간 장소. 지도 중심에서 가까운 순. 영역이 넓을수록 이름을 비교할 장소가 많아 느려지므로 장소 핀을 주는
	 * 폭까지만 받고, 넘으면 400 {@code MAP_AREA_TOO_LARGE}
	 */
	@Transactional(readOnly = true)
	public PagedResult<Place> search(MapArea area, PlaceKeyword keyword, int page, int size) {
		if (!area.fitsPlacePins()) {
			throw new ApiException(ErrorCode.MAP_AREA_TOO_LARGE);
		}

		return this.placeQueryRepository.search(area, keyword, page, size);
	}

}
