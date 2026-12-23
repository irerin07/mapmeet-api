package com.mapmeet.api.domain.place.api;

import com.mapmeet.api.domain.place.domain.PlaceKeyword;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** 장소 검색어. 앞뒤 공백은 빼고 길이를 센다 */
public record PlaceKeywordRequest(
		@NotNull(message = KEYWORD_MESSAGE) @Size(min = 2, max = 50, message = KEYWORD_MESSAGE) String keyword) {

	static final String KEYWORD_MESSAGE = "검색어는 2~50자로 입력해 주세요.";

	public PlaceKeywordRequest {
		// strip()은 줄바꿈 없는 공백(U+00A0)을 남긴다. PlaceKeyword가 단어를 나누는 공백과 기준을 맞춘다
		keyword = (keyword != null) ? keyword.replaceAll("(?U)^\\s+|\\s+$", "") : null;
	}

	PlaceKeyword toPlaceKeyword() {
		return new PlaceKeyword(this.keyword);
	}

}
