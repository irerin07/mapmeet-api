package com.mapmeet.api.global.response;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.mapmeet.api.global.paging.PagedResult;

/**
 * 목록 성공 응답. {"content": {"resources": [...]}, "search": {...}, "page": {...}}. search는 검색
 * 조건을 받는 목록에만, page는 페이징 목록에만 붙는다.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ResourcesResponse<T>(ResourcesContent<T> content, Object search, PageInfo page) {

	/** 페이징 없는 목록 */
	public static <T> ResourcesResponse<T> of(List<T> resources) {
		return new ResourcesResponse<>(new ResourcesContent<>(resources), null, null);
	}

	/** 페이징 목록 */
	public static <T> ResourcesResponse<T> of(PagedResult<T> result, int page, int size) {
		return of(result, page, size, null);
	}

	/** 검색 조건이 있는 페이징 목록. search에는 기본값까지 채운 실제 적용 조건을 넣는다 */
	public static <T> ResourcesResponse<T> of(PagedResult<T> result, int page, int size, Object search) {
		return new ResourcesResponse<>(new ResourcesContent<>(result.items()), search,
				PageInfo.of(page, size, result.items().size(), result.totalElements()));
	}

}
