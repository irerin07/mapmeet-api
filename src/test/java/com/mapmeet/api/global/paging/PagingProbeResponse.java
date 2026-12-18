package com.mapmeet.api.global.paging;

/** 페이징 규칙 확인용 응답 (테스트 소스에만 있다) */
public record PagingProbeResponse(int page, int size, long offset) {
}
