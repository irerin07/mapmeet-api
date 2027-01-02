package com.mapmeet.api.domain.member.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;

import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.meeting.domain.Participation;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.domain.member.domain.WithdrawnMemberArchive;
import com.mapmeet.api.support.IntegrationTestSupport;
import com.mapmeet.api.support.TestFixtures;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;

/** 회원 탈퇴. 되돌릴 수 없으므로 비밀번호를 다시 받는다 */
class WithdrawalApiTest extends IntegrationTestSupport {

	@Autowired
	JdbcTemplate jdbcTemplate;

	@Test
	void 탈퇴하면_204이고_개인정보는_보관으로_옮겨지고_모든_기기에서_로그아웃된다() throws Exception {
		Member member = this.fixtures.member();
		login(member);
		login(member);

		withdraw(member, TestFixtures.RAW_PASSWORD).andExpect(status().isNoContent());

		Member withdrawn = this.fixtures.find(Member.class, member.getId());
		assertThat(withdrawn.isWithdrawn()).isTrue();
		assertThat(withdrawn.getNickname()).isNull();
		assertThat(withdrawn.getWithdrawnAt()).isEqualTo(this.clock.now());
		WithdrawnMemberArchive archive = this.fixtures.find(WithdrawnMemberArchive.class, member.getId());
		assertThat(archive.getNickname()).isEqualTo(member.getNickname());
		assertThat(archive.getPurgeAt()).isEqualTo(this.clock.now().plusYears(1));
		assertThat(count("select count(*) from refresh_token where member_id = ?", member.getId())).isZero();
		assertThat(count("select count(*) from rejoin_restriction where ci_hash = ?", member.getCiHash())).isZero();
	}

	@Test
	void 참가_제한을_받은_적이_있으면_1년_동안_재가입을_막고_참가_기록은_남긴다() throws Exception {
		Member member = this.fixtures.member();
		Meeting meeting = this.fixtures.meeting(this.fixtures.member());
		Participation participation = this.fixtures.approved(meeting, member);
		this.jdbcTemplate.update("update meeting set status = 'ENDED', ended_at = meet_at where id = ?",
				meeting.getId());
		this.jdbcTemplate.update(
				"insert into sanction (member_id, type, starts_at, ends_at) values (?, 'RESTRICT_7D', ?, ?)",
				member.getId(), this.clock.now().minusDays(30), this.clock.now().minusDays(23));

		withdraw(member, TestFixtures.RAW_PASSWORD).andExpect(status().isNoContent());

		assertThat(this.jdbcTemplate.queryForObject(
				"select expires_at from rejoin_restriction where ci_hash = ? and reason = 'SANCTIONED'",
				LocalDateTime.class, member.getCiHash()))
			.isEqualTo(this.clock.now().plusYears(1));
		assertThat(this.fixtures.find(Participation.class, participation.getId()).getMember().getId())
			.isEqualTo(member.getId());
	}

	private ResultActions withdraw(Member member, String password) throws Exception {
		return this.mockMvc.perform(post("/api/me/withdrawal").with(this.auth.as(member))
			.contentType(MediaType.APPLICATION_JSON)
			.content("""
					{"password": "%s"}""".formatted(password)));
	}

	private void login(Member member) throws Exception {
		this.mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content("""
				{"email": "%s", "password": "%s"}""".formatted(member.getEmail(), TestFixtures.RAW_PASSWORD)))
			.andExpect(status().isOk());
	}

	private int count(String sql, Object parameter) {
		return this.jdbcTemplate.queryForObject(sql, Integer.class, parameter);
	}

}
