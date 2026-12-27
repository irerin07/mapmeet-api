package com.mapmeet.api.domain.place.domain;

import java.util.List;

/** 장소 검색어 */
public record PlaceKeyword(String value) {

	/** 공백으로 나눈 단어. 장소 이름에 모두 들어 있어야 찾는다 */
	public List<String> words() {
		return List.of(this.value.split("(?U)\\s+"));
	}

}
