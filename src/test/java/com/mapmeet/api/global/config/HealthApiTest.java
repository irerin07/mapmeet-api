package com.mapmeet.api.global.config;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.mapmeet.api.support.IntegrationTestSupport;
import org.junit.jupiter.api.Test;

/** 응답을 늘 JSON으로 하는 설정(WebConfig)이 상태 확인을 막으면, 멀쩡한 서버가 죽은 것으로 보인다 */
class HealthApiTest extends IntegrationTestSupport {

	@Test
	void 액추에이터_전용_형식을_원하는_상태_확인도_200() throws Exception {
		this.mockMvc.perform(get("/actuator/health").header("Accept", "application/vnd.spring-boot.actuator.v3+json"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value("UP"));
	}

}
