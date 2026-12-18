package com.mapmeet.api.global.paging;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 페이징 규칙 확인용 컨트롤러 (테스트 소스에만 있다). 실제 페이징 API와 같은 방식으로 page·size를 int로 받아 그대로 돌려준다.
 */
@RestController
public class PagingProbeController {

	@GetMapping("/test/paging")
	public PagingProbeResponse probe(
			@RequestParam(defaultValue = Paging.DEFAULT_PAGE) @Min(value = Paging.FIRST_PAGE,
					message = Paging.PAGE_MESSAGE) int page,
			@RequestParam(defaultValue = Paging.DEFAULT_SIZE) @Min(value = 1, message = Paging.SIZE_MESSAGE) @Max(
					value = Paging.MAX_SIZE, message = Paging.SIZE_MESSAGE) int size) {
		return new PagingProbeResponse(page, size, Paging.offset(page, size));
	}

}
