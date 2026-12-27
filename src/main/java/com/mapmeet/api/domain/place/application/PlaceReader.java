package com.mapmeet.api.domain.place.application;

import com.mapmeet.api.domain.place.domain.Place;
import com.mapmeet.api.domain.place.repository.PlaceRepository;
import com.mapmeet.api.global.error.ApiException;
import com.mapmeet.api.global.error.ErrorCode;
import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Component;

/** 다른 도메인이 장소를 얻는 입구. "쓸 수 있는 장소"의 판단을 여기에 둔다. 부르는 쪽 트랜잭션에 참여한다 */
@Component
@RequiredArgsConstructor
public class PlaceReader {

	private final PlaceRepository placeRepository;

	/** 쓸 수 있는 장소. 없거나 원본에서 사라져 숨긴 장소면 404 {@code PLACE_NOT_FOUND} */
	public Place getActive(long placeId) {
		return this.placeRepository.findByIdAndActiveTrue(placeId)
			.orElseThrow(() -> new ApiException(ErrorCode.PLACE_NOT_FOUND));
	}

}
