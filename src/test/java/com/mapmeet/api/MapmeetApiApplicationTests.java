package com.mapmeet.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.mapmeet.api.domain.category.Category;
import com.mapmeet.api.domain.category.CategoryQueryRepository;
import com.mapmeet.api.security.JwtTokenProvider;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class MapmeetApiApplicationTests {

	@Autowired JdbcTemplate jdbcTemplate;
	@Autowired CategoryQueryRepository categoryQueryRepository;
	@Autowired JwtTokenProvider jwtTokenProvider;
	@Autowired MockMvc mockMvc;

	@Test
	void flyway가_검증된_스키마를_모두_만든다() {
		Integer tables = jdbcTemplate.queryForObject(
				"SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = DATABASE() AND table_name <> 'flyway_schema_history'",
				Integer.class);
		Integer triggers = jdbcTemplate.queryForObject(
				"SELECT COUNT(*) FROM information_schema.triggers WHERE trigger_schema = DATABASE()", Integer.class);
		Integer procedures = jdbcTemplate.queryForObject(
				"SELECT COUNT(*) FROM information_schema.routines WHERE routine_schema = DATABASE() AND routine_type = 'PROCEDURE'",
				Integer.class);
		assertThat(tables).isEqualTo(14);
		assertThat(triggers).isEqualTo(1);
		assertThat(procedures).isEqualTo(2);
	}

	@Test
	@Transactional
	void querydsl로_카테고리를_조회한다() {
		assertThat(categoryQueryRepository.findActiveRoots())
				.extracting(Category::getName)
				.containsExactly("맛집", "운동", "대화", "기타");
	}

	@Test
	void 카테고리_API는_로그인_없이_열린다() throws Exception {
		mockMvc.perform(get("/api/categories"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].code").value("FOOD"));
	}

	@Test
	void 보호된_API는_토큰이_없으면_401() throws Exception {
		mockMvc.perform(get("/api/meetings")).andExpect(status().isUnauthorized());
	}

	@Test
	void 유효한_토큰이면_인증을_통과한다() throws Exception {
		String token = jwtTokenProvider.createAccessToken(1L, "USER");
		// 아직 없는 경로라 404지만, 401이 아니면 인증 필터를 통과한 것이다
		mockMvc.perform(get("/api/meetings").header("Authorization", "Bearer " + token))
				.andExpect(status().isNotFound());
		assertThat(jwtTokenProvider.authenticate(token + "x")).isEmpty();
	}
}
