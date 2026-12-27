package com.mapmeet.api.support;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;

import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.meeting.domain.MeetingStatus;
import com.mapmeet.api.domain.meeting.domain.ParticipationStatus;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.domain.member.domain.MemberRole;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.config.ScheduledTaskHolder;

/** 통합 테스트 하네스(픽스처, 인증, 시계, DB 정리)가 의도대로 동작하는지 확인한다 */
class IntegrationHarnessTest extends IntegrationTestSupport {

	@Autowired
	JdbcTemplate jdbcTemplate;

	@Autowired
	DatabaseCleaner databaseCleaner;

	@Autowired
	ObjectProvider<ScheduledTaskHolder> scheduledTaskHolders;

	@Test
	void 픽스처_모임은_방장_행을_만들고_승인하면_정원이_찬다() {
		Member host = this.fixtures.member();
		Meeting meeting = this.fixtures.meeting(host, (m) -> m.capacity(2));
		assertThat(meeting.getMeetAt()).isEqualTo(TestClock.DEFAULT_NOW.toLocalDate().plusDays(2).atTime(19, 0));

		var approved = this.fixtures.approved(meeting, this.fixtures.member());

		assertThat(approved.getStatus()).isEqualTo(ParticipationStatus.APPROVED);
		Meeting reloaded = this.fixtures.find(Meeting.class, meeting.getId());
		assertThat(reloaded.getApprovedCount()).isEqualTo(2);
		assertThat(reloaded.getStatus()).isEqualTo(MeetingStatus.FULL);
	}

	@Test
	void 테스트_중에는_주기_작업이_저절로_돌지_않는다() {
		assertThat(this.scheduledTaskHolders.stream()).flatExtracting(ScheduledTaskHolder::getScheduledTasks).isEmpty();
	}

	@Test
	void 운영자_픽스처는_ADMIN_역할이다() {
		assertThat(this.fixtures.admin().getRole()).isEqualTo(MemberRole.ADMIN);
	}

	@Test
	void 토큰은_시계를_따라_만료된다() throws Exception {
		var request = get("/api/not-found-for-auth-test").with(this.auth.as(this.fixtures.member()));
		// 인증을 통과하면 아직 없는 경로라 404, 실패하면 401
		this.mockMvc.perform(request).andExpect(status().isNotFound());

		this.clock.advance(Duration.ofMinutes(31)); // 액세스 토큰 30분
		this.mockMvc.perform(request).andExpect(status().isUnauthorized());
	}

	@Test
	void 정리기는_시드_카테고리만_남기고_비운다() {
		this.fixtures.meeting(this.fixtures.member());

		this.databaseCleaner.clean();

		assertThat(count("member")).isZero();
		assertThat(count("meeting")).isZero();
		assertThat(count("participation")).isZero();
		assertThat(count("category")).isEqualTo(4);
	}

	private int count(String table) {
		return this.jdbcTemplate.queryForObject("select count(*) from " + table, Integer.class);
	}

}
