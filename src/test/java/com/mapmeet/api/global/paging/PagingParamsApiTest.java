package com.mapmeet.api.global.paging;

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
 */
class PagingParamsApiTest extends IntegrationTestSupport {

	@Test
	void page와_size를_보내지_않으면_첫_페이지_20개다() throws Exception {
		probe("").andExpect(status().isOk())
			.andExpect(jsonPath("$.page").value(1))
			.andExpect(jsonPath("$.size").value(20))
			.andExpect(jsonPath("$.offset").value(0));
	}

	@Test
	void offset은_앞_페이지들의_개수만큼_건너뛴다() throws Exception {
		probe("?page=3&size=20").andExpect(status().isOk()).andExpect(jsonPath("$.offset").value(40));
	}

	@Test
	void size는_100까지_받는다() throws Exception {
		probe("?size=100").andExpect(status().isOk()).andExpect(jsonPath("$.size").value(100));
	}

	@ParameterizedTest
	@ValueSource(strings = { "0", "-1" })
	void page가_1보다_작으면_400으로_알린다(String page) throws Exception {
		probe("?page=" + page).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
			.andExpect(jsonPath("$.fieldErrors[0].field").value("page"))
			.andExpect(jsonPath("$.fieldErrors[0].message").value("page는 1 이상이어야 합니다."));
	}

	@ParameterizedTest
	@ValueSource(strings = { "0", "101" })
	void size가_1부터_100_사이가_아니면_400으로_알린다(String size) throws Exception {
		probe("?size=" + size).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
			.andExpect(jsonPath("$.fieldErrors[0].field").value("size"))
			.andExpect(jsonPath("$.fieldErrors[0].message").value("size는 1부터 100 사이여야 합니다."));
	}

	@Test
	void page가_숫자가_아니면_400으로_알린다() throws Exception {
		probe("?page=abc").andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
	}

	private ResultActions probe(String query) throws Exception {
		return this.mockMvc.perform(get("/test/paging" + query).with(this.auth.as(this.fixtures.member())));
	}

}
