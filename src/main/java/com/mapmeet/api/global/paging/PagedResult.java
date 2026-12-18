package com.mapmeet.api.global.paging;

import java.util.List;
import java.util.function.Function;

/**
 * 서비스가 돌려주는 페이징 결과.
 *
 * <p>
 * 기본은 fromFetched: 쿼리에서 Paging.fetchSize(size)개(size + 1)를 가져오면 하나가 더 있는지로 다음 페이지를 안다.
 * count 쿼리가 없다. 페이지 번호 버튼처럼 전체 개수가 꼭 필요한 화면만 count 쿼리를 따로 돌려 withTotal을 쓴다.
 */
public record PagedResult<T>(List<T> items, PageInfo page) {

	/** size + 1개까지 가져온 결과. 넘치는 하나는 버리고 다음 페이지가 있다고 표시한다 */
	public static <T> PagedResult<T> fromFetched(List<T> fetched, int page, int size) {
		boolean hasNext = fetched.size() > size;
		List<T> items = hasNext ? List.copyOf(fetched.subList(0, size)) : fetched;

		return new PagedResult<>(items, new PageInfo(page, size, hasNext, null));
	}

	/** 한 페이지(size개 이하)와 전체 개수 */
	public static <T> PagedResult<T> withTotal(List<T> items, int page, int size, long totalElements) {
		boolean hasNext = (long) page * size < totalElements;

		return new PagedResult<>(items, new PageInfo(page, size, hasNext, totalElements));
	}

	/** 항목만 다른 타입으로 바꾼다 (예: 엔티티 → 응답 DTO) */
	public <R> PagedResult<R> map(Function<? super T, ? extends R> mapper) {
		return new PagedResult<>(this.items.stream().<R>map(mapper).toList(), this.page);
	}

}
