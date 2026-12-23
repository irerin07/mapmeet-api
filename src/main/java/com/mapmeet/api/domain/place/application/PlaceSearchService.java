package com.mapmeet.api.domain.place.application;

import com.mapmeet.api.domain.place.domain.MapArea;
import com.mapmeet.api.domain.place.domain.Place;
import com.mapmeet.api.domain.place.domain.PlaceKeyword;
import com.mapmeet.api.domain.place.repository.PlaceQueryRepository;
import com.mapmeet.api.global.paging.PagedResult;
import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 모임을 열 장소 찾기 */
@Service
@RequiredArgsConstructor
public class PlaceSearchService {

	private final PlaceQueryRepository placeQueryRepository;

	/** 지도 영역 안에서 이름에 검색어가 들어간 장소. 지도 중심에서 가까운 순. 장소 핀과 달리 영역의 폭을 제한하지 않는다 */
	@Transactional(readOnly = true)
	public PagedResult<Place> search(MapArea area, PlaceKeyword keyword, int page, int size) {
		return this.placeQueryRepository.search(area, keyword, page, size);
	}

}
