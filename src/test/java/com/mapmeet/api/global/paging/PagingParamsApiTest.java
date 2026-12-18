package com.mapmeet.api.global.paging;

import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.mapmeet.api.support.IntegrationTestSupport;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import org.springframework.test.web.servlet.ResultActions;

/**
 * 페이징 규칙: Pageable 대신 page·size를 int로 받는다. page는 1부터, size는 기본 20·최대 100. 범위를 벗어나면 400.
 * 응답은 {"content": {"resources": [...]}, "page": {...}}.
 */
class PagingParamsApiTest extends IntegrationTestSupport {

	@Test
	void page와_size를_보내지_않으면_첫_페이지_20개다() throws Exception {
		probe("").andExpect(status().isOk())
			.andExpect(jsonPath("$.content.resources.length()").value(20))
			.andExpect(jsonPath("$.content.resources[0]").value(1))
			.andExpect(jsonPath("$.page.number").value(1))
			.andExpect(jsonPath("$.page.size").value(20));
	}

	@Test
	void 페이징_목록은_page에_전체_개수와_앞뒤_페이지_여부를_담는다() throws Exception {
		// 전체 45개, 20개씩: 1~20 / 21~40 / 41~45
		probe("?page=2&size=20").andExpect(status().isOk())
			.andExpect(jsonPath("$.content.resources[0]").value(21))
			.andExpect(jsonPath("$.page.number").value(2))
			.andExpect(jsonPath("$.page.size").value(20))
			.andExpect(jsonPath("$.page.numberOfElements").value(20))
			.andExpect(jsonPath("$.page.totalElements").value(45))
			.andExpect(jsonPath("$.page.totalPages").value(3))
			.andExpect(jsonPath("$.page.hasNext").value(true))
			.andExpect(jsonPath("$.page.hasPrevious").value(true));
	}

	@Test
	void 마지막_페이지는_남은_항목만_담고_다음_페이지가_없다() throws Exception {
		probe("?page=3&size=20").andExpect(status().isOk())
			.andExpect(jsonPath("$.content.resources", contains(41, 42, 43, 44, 45)))
			.andExpect(jsonPath("$.page.numberOfElements").value(5))
			.andExpect(jsonPath("$.page.hasNext").value(false));
	}

	@Test
	void 검색_조건이_없는_목록에는_search가_없다() throws Exception {
		probe("").andExpect(jsonPath("$.search").doesNotExist());
	}

	@Test
	void 검색_목록은_적용된_검색_조건을_search로_돌려준다() throws Exception {
		this.mockMvc.perform(get("/test/paging/search?keyword=감자탕").with(this.auth.as(this.fixtures.member())))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.search.keyword").value("감자탕"))
			.andExpect(jsonPath("$.page.totalElements").value(3));
	}

	@Test
	void size는_100까지_받는다() throws Exception {
		probe("?size=100").andExpect(status().isOk()).andExpect(jsonPath("$.page.size").value(100));
	}

	@ParameterizedTest
	@ValueSource(strings = { "0", "-1" })
	void page가_1보다_작으면_400으로_알린다(String page) throws Exception {
		probe("?page=" + page).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"))
			.andExpect(jsonPath("$.error.fieldErrors[0].field").value("page"))
			.andExpect(jsonPath("$.error.fieldErrors[0].message").value("page는 1 이상이어야 합니다."));
	}

	@ParameterizedTest
	@ValueSource(strings = { "0", "101" })
	void size가_1부터_100_사이가_아니면_400으로_알린다(String size) throws Exception {
		probe("?size=" + size).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"))
			.andExpect(jsonPath("$.error.fieldErrors[0].field").value("size"))
			.andExpect(jsonPath("$.error.fieldErrors[0].message").value("size는 1부터 100 사이여야 합니다."));
	}

	@Test
	void page가_숫자가_아니면_400으로_알린다() throws Exception {
		probe("?page=abc").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("INVALID_REQUEST"));
	}

	private ResultActions probe(String query) throws Exception {
		return this.mockMvc.perform(get("/test/paging" + query).with(this.auth.as(this.fixtures.member())));
	}

}
