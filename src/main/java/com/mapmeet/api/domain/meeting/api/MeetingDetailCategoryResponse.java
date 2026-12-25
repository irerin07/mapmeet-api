package com.mapmeet.api.domain.meeting.api;

import com.mapmeet.api.domain.category.domain.Category;

/** 모임 상세의 카테고리. 수정 화면이 지금 카테고리를 그대로 보낼 수 있게 ID도 준다 (숨긴 카테고리는 카테고리 목록에 없다) */
public record MeetingDetailCategoryResponse(Long id, String code, String name) {

	static MeetingDetailCategoryResponse from(Category category) {
		return new MeetingDetailCategoryResponse(category.getId(), category.getCode(), category.getName());
	}

}
