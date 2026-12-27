package com.mapmeet.api.global.paging;

import java.util.List;
import java.util.stream.LongStream;

import com.mapmeet.api.global.response.ApiResponse;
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

	/** 기본 방식: size + 1개를 가져와 다음 페이지 여부만 안다 */
	@GetMapping("/test/paging")
	public ApiResponse<List<Long>> probe(
			@RequestParam(defaultValue = Paging.DEFAULT_PAGE) @Min(value = Paging.FIRST_PAGE,
					message = Paging.PAGE_MESSAGE) int page,
			@RequestParam(defaultValue = Paging.DEFAULT_SIZE) @Min(value = 1, message = Paging.SIZE_MESSAGE) @Max(
					value = Paging.MAX_SIZE, message = Paging.SIZE_MESSAGE) int size,
			@RequestParam(defaultValue = "45") long total) {
		List<Long> fetched = numbers(Paging.offset(page, size), Paging.fetchSize(size), total);

		return ApiResponse.paged(PagedResult.fromFetched(fetched, page, size));
	}

	/** 페이지 번호 화면용: 전체 개수를 함께 센다 */
	@GetMapping("/test/paging/counted")
	public ApiResponse<List<Long>> counted(
			@RequestParam(defaultValue = Paging.DEFAULT_PAGE) @Min(value = Paging.FIRST_PAGE,
					message = Paging.PAGE_MESSAGE) int page,
			@RequestParam(defaultValue = Paging.DEFAULT_SIZE) @Min(value = 1, message = Paging.SIZE_MESSAGE) @Max(
					value = Paging.MAX_SIZE, message = Paging.SIZE_MESSAGE) int size,
			@RequestParam(defaultValue = "45") long total) {
		List<Long> items = numbers(Paging.offset(page, size), size, total);

		return ApiResponse.paged(PagedResult.withTotal(items, page, size, total));
	}

	private static List<Long> numbers(long offset, int limit, long total) {
		return LongStream.rangeClosed(offset + 1, Math.min(offset + limit, total)).boxed().toList();
	}

}
