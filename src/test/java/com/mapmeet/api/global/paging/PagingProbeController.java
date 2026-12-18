package com.mapmeet.api.global.paging;

import java.util.List;
import java.util.stream.LongStream;

import com.mapmeet.api.global.response.ResourcesResponse;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 페이징 규칙 확인용 컨트롤러 (테스트 소스에만 있다). 실제 목록 API와 같은 방식으로 page·size를 int로 받는다. 항목은 1부터 total까지의
 * 번호다.
 */
@RestController
public class PagingProbeController {

	@GetMapping("/test/paging")
	public ResourcesResponse<Long> probe(
			@RequestParam(defaultValue = Paging.DEFAULT_PAGE) @Min(value = Paging.FIRST_PAGE,
					message = Paging.PAGE_MESSAGE) int page,
			@RequestParam(defaultValue = Paging.DEFAULT_SIZE) @Min(value = 1, message = Paging.SIZE_MESSAGE) @Max(
					value = Paging.MAX_SIZE, message = Paging.SIZE_MESSAGE) int size,
			@RequestParam(defaultValue = "45") long total) {
		return ResourcesResponse.of(numbers(page, size, total), page, size);
	}

	@GetMapping("/test/paging/search")
	public ResourcesResponse<Long> search(
			@RequestParam(defaultValue = Paging.DEFAULT_PAGE) @Min(value = Paging.FIRST_PAGE,
					message = Paging.PAGE_MESSAGE) int page,
			@RequestParam(defaultValue = Paging.DEFAULT_SIZE) @Min(value = 1, message = Paging.SIZE_MESSAGE) @Max(
					value = Paging.MAX_SIZE, message = Paging.SIZE_MESSAGE) int size,
			@RequestParam(defaultValue = "") String keyword) {
		return ResourcesResponse.of(numbers(page, size, 3), page, size, new PagingProbeSearch(keyword));
	}

	private static PagedResult<Long> numbers(int page, int size, long total) {
		long offset = Paging.offset(page, size);
		List<Long> items = LongStream.rangeClosed(offset + 1, Math.min(offset + size, total)).boxed().toList();

		return new PagedResult<>(items, total);
	}

}
