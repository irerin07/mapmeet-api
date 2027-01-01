package com.mapmeet.api.domain.meeting.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import com.mapmeet.api.domain.meeting.domain.CancelRequest;
import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.meeting.repository.CancelRequestRepository;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.support.IntegrationTestSupport;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;

/** 동의 취소가 최근 30일에 3번이면 7일 동안 모임을 만들 수 없고 제재 기록이 남는다. 횟수와 기간의 경계값은 도메인·쿼리 테스트가 맡는다 */
class AgreedCancelRestrictionTest extends IntegrationTestSupport {

	@Autowired
	CancelRequestRepository cancelRequestRepository;

	@Autowired
	JdbcTemplate jdbcTemplate;

	@Test
	void 세_번째_동의_취소부터_7일_동안_개설을_막고_제재_기록을_남긴다() throws Exception {
		Member host = fixtures.member();

		cancelByAgreement(host);
		cancelByAgreement(host);
		assertThat(createRestrictedUntil(host)).isNull();
		assertThat(sanctions()).isEmpty();

		clock.advance(Duration.ofHours(1));
		cancelByAgreement(host);

		LocalDateTime until = clock.now().plusDays(7);
		assertThat(createRestrictedUntil(host)).isEqualTo(until);
		assertThat(fixtures.find(Member.class, host.getId()).getRestrictedUntil()).isNull();
		assertThat(sanctions()).singleElement().satisfies((sanction) -> {
			assertThat(sanction).containsEntry("member_id", host.getId()).containsEntry("type", "CREATE_RESTRICT_7D");
			assertThat(sanction).containsEntry("starts_at", clock.now()).containsEntry("ends_at", until);
		});
	}

	/** 24시간 개설 금지와 겹치면 더 늦게 끝나는 쪽이 남는다 */
	@Test
	void 이미_더_늦게_끝나는_개설_제한이_있으면_종료_시각은_그대로고_기록만_남긴다() throws Exception {
		Member host = fixtures.member();
		LocalDateTime later = clock.now().plusDays(8);
		this.jdbcTemplate.update("update member set create_restricted_until = ? where id = ?", later, host.getId());

		cancelByAgreement(host);
		cancelByAgreement(host);
		cancelByAgreement(host);

		assertThat(createRestrictedUntil(host)).isEqualTo(later);
		assertThat(sanctions()).hasSize(1);
	}

	/** 참가자가 한 명뿐인 모임이라 그 사람이 동의하면 바로 취소된다 */
	private void cancelByAgreement(Member host) throws Exception {
		Meeting meeting = fixtures.meeting(host);
		Member participant = fixtures.member();
		fixtures.approved(meeting, participant);
		CancelRequest request = this.cancelRequestRepository
			.save(CancelRequest.open(fixtures.find(Meeting.class, meeting.getId()), "개인 사정", clock.now()));

		this.mockMvc
			.perform(post("/api/meetings/{meetingId}/cancel-requests/{cancelRequestId}/votes", meeting.getId(),
					request.getId())
				.with(auth.as(participant))
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"agree\": true}"))
			.andExpect(status().isNoContent());
	}

	private LocalDateTime createRestrictedUntil(Member member) {
		return fixtures.find(Member.class, member.getId()).getCreateRestrictedUntil();
	}

	private List<Map<String, Object>> sanctions() {
		return this.jdbcTemplate.queryForList("select * from sanction");
	}

}
