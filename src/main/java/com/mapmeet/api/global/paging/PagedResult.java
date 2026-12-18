package com.mapmeet.api.global.paging;

import java.util.List;
import java.util.function.Function;

/** 서비스가 돌려주는 페이징 결과. 한 페이지의 항목과 조건에 맞는 전체 개수 */
public record PagedResult<T>(List<T> items, long totalElements) {

	/** 항목만 다른 타입으로 바꾼다 (예: 엔티티 → 응답 DTO) */
	public <R> PagedResult<R> map(Function<? super T, ? extends R> mapper) {
		return new PagedResult<>(this.items.stream().<R>map(mapper).toList(), this.totalElements);
	}

}
