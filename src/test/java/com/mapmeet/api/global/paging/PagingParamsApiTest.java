package com.mapmeet.api.global.paging;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.mapmeet.api.support.IntegrationTestSupport;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import org.springframework.test.web.servlet.ResultActions;

/**
 * 페이징 규칙: Pageable 대신 page·size를 int로 받는다. page는 1부터, size는 기본 20·최대 100. 범위를 벗어나면 400.
 * 응답은 {"data": [...], "page": {number, size, hasNext[, totalElements]}}.
 */
class PagingParamsApiTest extends IntegrationTestSupport {

	@Test
	void page와_size를_보내지_않으면_첫_페이지_20개다() throws Exception {
		probe("/test/paging").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.length()").value(20))
			.andExpect(jsonPath("$.data[0]").value(1))
			.andExpect(jsonPath("$.page.number").value(1))
			.andExpect(jsonPath("$.page.size").value(20));
	}

	@Test
	void 기본_페이징은_다음_페이지_여부만_알리고_전체_개수는_없다() throws Exception {
		// 전체 45개, 20개씩: 1~20 / 21~40 / 41~45
		probe("/test/paging?page=2&size=20").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.length()").value(20))
			.andExpect(jsonPath("$.data[0]").value(21))
			.andExpect(jsonPath("$.page.number").value(2))
			.andExpect(jsonPath("$.page.hasNext").value(true))
			.andExpect(content().string(not(containsString("totalElements"))));
	}

	@Test
	void 마지막_페이지는_남은_항목만_담고_다음_페이지가_없다() throws Exception {
		probe("/test/paging?page=3&size=20").andExpect(status().isOk())
			.andExpect(jsonPath("$.data", contains(41, 42, 43, 44, 45)))
			.andExpect(jsonPath("$.page.hasNext").value(false));
	}

	@Test
	void 남은_항목이_size와_딱_맞으면_다음_페이지가_없다() throws Exception {
		probe("/test/paging?page=2&size=20&total=40").andExpect(jsonPath("$.data.length()").value(20))
			.andExpect(jsonPath("$.page.hasNext").value(false));
	}

	@Test
	void 전체_개수를_세는_목록은_totalElements를_함께_준다() throws Exception {
		probe("/test/paging/counted?page=2&size=20").andExpect(status().isOk())
			.andExpect(jsonPath("$.data[0]").value(21))
			.andExpect(jsonPath("$.page.hasNext").value(true))
			.andExpect(jsonPath("$.page.totalElements").value(45));
	}

	@Test
	void size는_100까지_받는다() throws Exception {
		probe("/test/paging?size=100").andExpect(status().isOk()).andExpect(jsonPath("$.page.size").value(100));
	}

	@ParameterizedTest
	@ValueSource(strings = { "0", "-1" })
	void page가_1보다_작으면_400으로_알린다(String page) throws Exception {
		probe("/test/paging?page=" + page).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"))
			.andExpect(jsonPath("$.error.fieldErrors[0].field").value("page"))
			.andExpect(jsonPath("$.error.fieldErrors[0].message").value("page는 1 이상이어야 합니다."));
	}

	@ParameterizedTest
	@ValueSource(strings = { "0", "101" })
	void size가_1부터_100_사이가_아니면_400으로_알린다(String size) throws Exception {
		probe("/test/paging?size=" + size).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"))
			.andExpect(jsonPath("$.error.fieldErrors[0].field").value("size"))
			.andExpect(jsonPath("$.error.fieldErrors[0].message").value("size는 1부터 100 사이여야 합니다."));
	}

	@Test
	void page가_숫자가_아니면_400으로_알린다() throws Exception {
		probe("/test/paging?page=abc").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("INVALID_REQUEST"));
	}

	@Test
	void 페이징이_없는_목록에는_page가_없다() throws Exception {
		this.mockMvc.perform(get("/api/categories"))
			.andExpect(jsonPath("$.data[0].code").value("FOOD"))
			.andExpect(content().string(not(containsString("\"page\""))));
	}

	private ResultActions probe(String uri) throws Exception {
		return this.mockMvc.perform(get(uri).with(this.auth.as(this.fixtures.member())));
	}

}
