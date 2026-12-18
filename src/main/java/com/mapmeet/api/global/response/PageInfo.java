package com.mapmeet.api.global.response;

import com.mapmeet.api.global.paging.Paging;

/**
 * 페이징 목록의 page 정보. number는 1부터 센다.
 *
 * @param number 지금 페이지 번호 (1부터)
 * @param size 요청한 페이지 크기
 * @param numberOfElements 이 페이지에 실제로 담긴 개수 (마지막 페이지는 size보다 적다)
 * @param totalElements 조건에 맞는 전체 개수
 * @param totalPages 전체 페이지 수 (결과가 없으면 0)
 * @param hasNext 다음 페이지가 있는지
 * @param hasPrevious 이전 페이지가 있는지
 */
public record PageInfo(int number, int size, int numberOfElements, long totalElements, int totalPages, boolean hasNext,
		boolean hasPrevious) {

	public static PageInfo of(int page, int size, int numberOfElements, long totalElements) {
		int totalPages = (int) ((totalElements + size - 1) / size);

		return new PageInfo(page, size, numberOfElements, totalElements, totalPages, page < totalPages,
				page > Paging.FIRST_PAGE && totalPages > 0);
	}

}
