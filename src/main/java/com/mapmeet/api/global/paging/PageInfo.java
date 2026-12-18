package com.mapmeet.api.global.paging;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * 페이징 목록의 page 정보.
 *
 * @param number 지금 페이지 번호 (1부터)
 * @param size 요청한 페이지 크기
 * @param hasNext 다음 페이지가 있는지
 * @param totalElements 조건에 맞는 전체 개수. 전체 개수를 세는 목록에만 있다 (PagedResult.withTotal)
 */
public record PageInfo(int number, int size, boolean hasNext,
		@JsonInclude(JsonInclude.Include.NON_NULL) Long totalElements) {
}
