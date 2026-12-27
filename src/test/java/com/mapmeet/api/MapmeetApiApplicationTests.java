package com.mapmeet.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.mapmeet.api.domain.category.domain.Category;
import com.mapmeet.api.domain.category.repository.CategoryQueryRepository;
import com.mapmeet.api.global.security.JwtTokenProvider;
import com.mapmeet.api.support.IntegrationTestSupport;
import java.util.List;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

class MapmeetApiApplicationTests extends IntegrationTestSupport {

	@Autowired
	JdbcTemplate jdbcTemplate;

	@Autowired
	CategoryQueryRepository categoryQueryRepository;

	@Autowired
	JwtTokenProvider jwtTokenProvider;

	@Test
	void flyway가_필요한_표를_모두_만든다() {
		List<String> tables = jdbcTemplate.queryForList(
				"SELECT table_name FROM information_schema.tables WHERE table_schema = DATABASE()", String.class);
		assertThat(tables).contains("cancel_request", "cancel_vote", "category", "chat_message", "district", "meeting",
				"province", "member", "member_agreement", "participation", "penalty_event", "place", "refresh_token",
				"rejoin_restriction", "report", "sanction", "shedlock", "withdrawn_member_archive");
	}

	@Test
	void flyway가_필요한_트리거와_프로시저를_모두_만든다() {
		List<String> triggers = jdbcTemplate.queryForList(
				"SELECT trigger_name FROM information_schema.triggers WHERE trigger_schema = DATABASE()", String.class);
		List<String> procedures = jdbcTemplate.queryForList(
				"SELECT routine_name FROM information_schema.routines WHERE routine_schema = DATABASE() AND routine_type = 'PROCEDURE'",
				String.class);
		assertThat(triggers).contains("trg_participation_reapply");
		assertThat(procedures).contains("withdraw_member", "purge_withdrawn_member");
	}

	@Test
	@Transactional
	void querydsl로_카테고리를_조회한다() {
		assertThat(categoryQueryRepository.findActiveRoots()).extracting(Category::getName)
			.containsExactly("맛집", "운동", "대화", "기타");
	}

	@Test
	void 카테고리_API는_로그인_없이_열린다() throws Exception {
		mockMvc.perform(get("/api/categories"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data[0].code").value("FOOD"));
	}

	@Test
	void 보호된_API는_토큰이_없으면_401() throws Exception {
		mockMvc.perform(get("/api/meetings")).andExpect(status().isUnauthorized());
	}

	@Test
	void 유효한_토큰이면_인증을_통과한다() throws Exception {
		String token = jwtTokenProvider.createAccessToken(1L, "USER");
		// 아직 없는 경로라 404지만, 401이 아니면 인증 필터를 통과한 것이다
		mockMvc.perform(get("/api/not-found-for-auth-test").header("Authorization", "Bearer " + token))
			.andExpect(status().isNotFound());
		assertThat(jwtTokenProvider.authenticate(token + "x")).isEmpty();
	}

}
