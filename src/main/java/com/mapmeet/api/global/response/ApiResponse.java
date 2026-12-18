package com.mapmeet.api.global.response;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.mapmeet.api.global.paging.PageInfo;
import com.mapmeet.api.global.paging.PagedResult;

/**
 * 모든 성공 응답의 모양. 단건은 {"data": {...}}, 목록은 {"data": [...]}, 페이징 목록은 {"data": [...], "page":
 * {...}}. 오류는 ErrorResponse({"error": {...}})다.
 */
public record ApiResponse<T>(T data, @JsonInclude(JsonInclude.Include.NON_NULL) PageInfo page) {

	/** 단건, 또는 페이징 없는 목록 */
	public static <T> ApiResponse<T> of(T data) {
		return new ApiResponse<>(data, null);
	}

	/** 페이징 목록 */
	public static <T> ApiResponse<List<T>> paged(PagedResult<T> result) {
		return new ApiResponse<>(result.items(), result.page());
	}

}
