package com.mapmeet.api.domain.member.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import com.mapmeet.api.domain.chat.domain.ChatMessage;
import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.meeting.domain.Participation;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.domain.report.domain.Report;
import com.mapmeet.api.domain.report.domain.ReportReasonCode;
import com.mapmeet.api.domain.sanction.domain.PenaltyEvent;
import com.mapmeet.api.domain.sanction.domain.PenaltyType;
import com.mapmeet.api.domain.sanction.domain.Sanction;
import com.mapmeet.api.domain.sanction.domain.SanctionType;
import com.mapmeet.api.support.IntegrationTestSupport;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** 탈퇴 1년 뒤 파기에서 무엇을 지우고 무엇을 남기는지. 언제 누구를 파기하는지는 WithdrawnMemberPurgeSchedulerTest가 맡는다 */
class WithdrawnMemberPurgeTest extends IntegrationTestSupport {

	@Autowired
	MemberPurgeService memberPurgeService;

	@Autowired
	WithdrawnMemberPurgeService withdrawnMemberPurgeService;

	@Autowired
	WithdrawalCompleteService withdrawalCompleteService;

	@Autowired
	EntityManager entityManager;

	@Autowired
	JdbcTemplate jdbcTemplate;

	@Autowired
	PlatformTransactionManager transactionManager;

	private Member withdrawn;

	private Member other;

	private Meeting meeting;

	private Participation participation;

	@BeforeEach
	void setUp() {
		this.withdrawn = this.fixtures.member();
		this.other = this.fixtures.member();
		this.meeting = this.fixtures.meeting(this.other);
		this.participation = this.fixtures.approved(this.meeting, this.withdrawn);
		this.jdbcTemplate.update("update meeting set status = 'ENDED', ended_at = meet_at where id = ?",
				this.meeting.getId());
	}

	@Test
	void 보관_정보와_위반과_제재를_지우고_회원_행과_참가_기록은_남긴다() {
		PenaltyEvent penalty = save(
				new PenaltyEvent(this.withdrawn, PenaltyType.NO_SHOW, this.participation, this.clock.now()));
		save(Sanction.builder()
			.member(this.withdrawn)
			.type(SanctionType.WARNING)
			.penaltyEvent(penalty)
			.startsAt(this.clock.now())
			.build());
		withdraw();

		this.memberPurgeService.purge(this.withdrawn.getId());

		assertThat(ids("select member_id from withdrawn_member_archive")).isEmpty();
		assertThat(ids("select id from sanction")).isEmpty();
		assertThat(ids("select id from penalty_event")).isEmpty();
		assertThat(this.fixtures.find(Member.class, this.withdrawn.getId()).isWithdrawn()).isTrue();
		assertThat(ids("select id from participation")).contains(this.participation.getId());
	}

	@Test
	void 관련된_신고는_처리가_끝난_것만_지운다() {
		reportsAboutWithdrawn().forEach(this::resolve);
		List<Long> unresolved = reportsAboutWithdrawnExceptAppeal().stream().map(Report::getId).toList();
		Report unrelated = save(
				Report.againstMeeting(this.other, this.meeting, ReportReasonCode.OTHER, "탈퇴 회원과 관계없는 신고"));
		resolve(unrelated);
		withdraw();

		this.memberPurgeService.purge(this.withdrawn.getId());

		assertThat(ids("select id from report")).containsAll(unresolved).contains(unrelated.getId()).hasSize(4);
	}

	/** 근거 신고가 지워져도 다른 회원이 받은 제재는 그대로여야 한다 */
	@Test
	void 지운_신고를_근거로_한_다른_회원의_제재는_근거만_비우고_남긴다() {
		Report report = save(Report.againstMember(this.withdrawn, this.other, ReportReasonCode.HARASSMENT, "욕설"));
		resolve(report);
		Sanction ban = save(Sanction.builder()
			.member(this.other)
			.type(SanctionType.BAN)
			.report(report)
			.startsAt(this.clock.now())
			.build());
		withdraw();

		this.memberPurgeService.purge(this.withdrawn.getId());

		assertThat(ids("select id from report")).isEmpty();
		assertThat(ids("select id from sanction where type = 'BAN' and report_id is null"))
			.containsExactly(ban.getId());
	}

	/** 첫 파기 때 보관 정보를 지우므로, 보관 기한만 보면 이 회원을 다시 찾지 못해 신고가 영원히 남는다 */
	@Test
	void 파기할_때_처리_중이던_신고는_처리가_끝난_뒤_다음_실행에서_지운다() {
		List<Report> reports = reportsAboutWithdrawn();
		withdraw();
		this.memberPurgeService.purge(this.withdrawn.getId());
		assertThat(ids("select id from report")).hasSize(4);
		reports.forEach(this::resolve);

		this.withdrawnMemberPurgeService.purgeDue();

		assertThat(ids("select id from report")).isEmpty();
	}

	@Test
	void 아직_보관_중인_탈퇴_회원과_활동_중인_회원의_처리된_신고는_지우지_않는다() {
		reportsAboutWithdrawn().forEach(this::resolve);
		withdraw();
		Member active = this.fixtures.member();
		resolve(save(Report.againstMember(active, this.other, ReportReasonCode.SPAM, "활동 중인 회원의 신고")));

		this.withdrawnMemberPurgeService.purgeDue();

		assertThat(ids("select id from report")).hasSize(5);
	}

	/** 탈퇴 회원이 신고자, 대상, 대상 메시지를 쓴 사람, 대상 참가 기록의 주인인 신고 하나씩 */
	private List<Report> reportsAboutWithdrawn() {
		Report appeal = save(Report.attendanceAppeal(this.other, this.participation, "참가 기록 이의"));

		return List.of(appeal, save(reportByWithdrawn()), save(reportAgainstWithdrawn()), save(reportOnMessage()));
	}

	/** 출석 이의는 참가 1건에 하나뿐이라 처리가 끝난 것과 함께 만들 수 없다 */
	private List<Report> reportsAboutWithdrawnExceptAppeal() {
		return List.of(save(reportByWithdrawn()), save(reportAgainstWithdrawn()), save(reportOnMessage()));
	}

	private Report reportByWithdrawn() {
		return Report.againstMember(this.withdrawn, this.other, ReportReasonCode.SPAM, "탈퇴 회원이 한 신고");
	}

	private Report reportAgainstWithdrawn() {
		return Report.againstMember(this.other, this.withdrawn, ReportReasonCode.SPAM, "탈퇴 회원을 신고");
	}

	private Report reportOnMessage() {
		ChatMessage message = save(new ChatMessage(this.meeting, this.withdrawn, "메시지"));

		return Report.againstMessage(this.other, message, ReportReasonCode.SPAM, "탈퇴 회원의 메시지를 신고");
	}

	/** 신고를 처리하는 기능이 아직 없어 상태를 SQL로 바꾼다 */
	private void resolve(Report report) {
		this.jdbcTemplate.update("update report set status = 'RESOLVED' where id = ?", report.getId());
	}

	private void withdraw() {
		this.withdrawalCompleteService.withdraw(this.withdrawn.getId(), this.withdrawn.getPasswordHash());
	}

	private <T> T save(T entity) {
		new TransactionTemplate(this.transactionManager)
			.executeWithoutResult((status) -> this.entityManager.persist(entity));

		return entity;
	}

	private List<Long> ids(String sql) {
		return this.jdbcTemplate.queryForList(sql, Long.class);
	}

}
