package com.mapmeet.api.domain.meeting.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDateTime;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.meeting.domain.OverdueApplication;
import com.mapmeet.api.domain.meeting.domain.Participation;
import com.mapmeet.api.domain.meeting.domain.ParticipationStatus;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.global.error.ApiException;
import com.mapmeet.api.support.IntegrationTestSupport;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** 거절할 신청을 찾은 뒤 잠그기까지 상황이 바뀐 경우. 잠근 뒤의 값으로 다시 판단해야 한다 */
class OverdueApplicationRejectServiceTest extends IntegrationTestSupport {

	@Autowired
	OverdueApplicationRejectService service;

	@Autowired
	JdbcTemplate jdbcTemplate;

	@Autowired
	PlatformTransactionManager transactionManager;

	@Test
	void 자동_거절하면_거절_상태가_되고_자동_거절_표시와_결정_시각이_남는다() {
		Member applicant = fixtures.member();
		Meeting meeting = fixtures.meeting(fixtures.member());
		Participation participation = fixtures.requested(meeting, applicant);

		reject(participation, applicant, meeting);

		Participation rejected = fixtures.find(Participation.class, participation.getId());
		assertThat(rejected.getStatus()).isEqualTo(ParticipationStatus.REJECTED);
		assertThat(rejected.isAutoRejected()).isTrue();
		assertThat(rejected.getDecidedAt()).isEqualTo(meeting.getCancelDeadlineAt());
	}

	@Test
	void 찾은_뒤_신청_마감이_미뤄진_신청은_거절하지_않는다() {
		Member applicant = fixtures.member();
		Meeting meeting = fixtures.meeting(fixtures.member());
		Participation participation = fixtures.requested(meeting, applicant);
		LocalDateTime foundAt = meeting.getCancelDeadlineAt();
		this.jdbcTemplate.update("update meeting set cancel_deadline_at = meet_at where id = ?", meeting.getId());

		this.service.reject(new OverdueApplication(participation.getId(), applicant.getId(), meeting.getId()), foundAt);

		assertThat(statusOf(participation)).isEqualTo(ParticipationStatus.REQUESTED);
	}

	@Test
	void 찾은_뒤_승인된_신청은_거절하지_않는다() {
		Member applicant = fixtures.member();
		Meeting meeting = fixtures.meeting(fixtures.member());
		Participation participation = fixtures.approved(meeting, applicant);

		this.service.reject(new OverdueApplication(participation.getId(), applicant.getId(), meeting.getId()),
				meeting.getCancelDeadlineAt());

		assertThat(statusOf(participation)).isEqualTo(ParticipationStatus.APPROVED);
	}

	/** 신청 하나의 상태만 바꾸므로 신청자의 다른 요청과 겹칠 일이 없다 */
	@Test
	void 신청자의_회원_행이_잠겨_있어도_기다리지_않고_거절한다() {
		Member applicant = fixtures.member();
		Meeting meeting = fixtures.meeting(fixtures.member());
		Participation participation = fixtures.requested(meeting, applicant);

		new TransactionTemplate(this.transactionManager).executeWithoutResult((status) -> {
			lockRow("member", applicant.getId());
			assertThatCode(() -> CompletableFuture.runAsync(() -> reject(participation, applicant, meeting))
				.orTimeout(30, TimeUnit.SECONDS)
				.join()).doesNotThrowAnyException();
		});

		assertThat(statusOf(participation)).isEqualTo(ParticipationStatus.REJECTED);
	}

	/** 모임을 잠그지 않으면 방장이 일정을 미루는 사이 옛 마감 시각으로 거절할 수 있다 */
	@Test
	void 다른_요청이_모임을_잡고_있으면_거절하지_않는다() {
		Member applicant = fixtures.member();
		Meeting meeting = fixtures.meeting(fixtures.member());
		Participation participation = fixtures.requested(meeting, applicant);

		new TransactionTemplate(this.transactionManager).executeWithoutResult((status) -> {
			lockRow("meeting", meeting.getId());
			assertThatThrownBy(() -> CompletableFuture.runAsync(() -> reject(participation, applicant, meeting))
				.orTimeout(30, TimeUnit.SECONDS)
				.join()).hasRootCauseInstanceOf(ApiException.class);
		});

		assertThat(statusOf(participation)).isEqualTo(ParticipationStatus.REQUESTED);
	}

	private void reject(Participation participation, Member applicant, Meeting meeting) {
		this.service.reject(new OverdueApplication(participation.getId(), applicant.getId(), meeting.getId()),
				meeting.getCancelDeadlineAt());
	}

	private void lockRow(String table, long id) {
		this.jdbcTemplate.queryForObject("select id from " + table + " where id = ? for update", Long.class, id);
	}

	private ParticipationStatus statusOf(Participation participation) {
		return fixtures.find(Participation.class, participation.getId()).getStatus();
	}

}
