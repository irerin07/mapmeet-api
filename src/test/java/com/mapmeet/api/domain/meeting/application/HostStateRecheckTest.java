package com.mapmeet.api.domain.meeting.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDateTime;
import java.util.Set;
import java.util.UUID;

import com.mapmeet.api.domain.meeting.domain.GenderCondition;
import com.mapmeet.api.domain.meeting.domain.JoinType;
import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.meeting.domain.Participation;
import com.mapmeet.api.domain.meeting.domain.ParticipationCondition;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.global.error.ErrorCode;
import com.mapmeet.api.support.IntegrationTestSupport;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * 로그인을 확인한 뒤 서비스에 닿기 전에 탈퇴하거나 정지된 회원. 그 뒤에 보낸 요청은 로그인 확인에서 막히므로, 그사이의 틈은 서비스를 직접 불러 검사한다
 */
class HostStateRecheckTest extends IntegrationTestSupport {

	private static final ParticipationCondition ANYONE = new ParticipationCondition(GenderCondition.ANY, Set.of());

	@Autowired
	MeetingCreateService meetingCreateService;

	@Autowired
	MeetingCancelService meetingCancelService;

	@Autowired
	MeetingEditService meetingEditService;

	@Autowired
	ParticipationApplyService participationApplyService;

	@Autowired
	JdbcTemplate jdbcTemplate;

	@Test
	void 정지된_회원은_모임을_열_수_없다() {
		Member host = this.fixtures.member();
		Meeting sample = this.fixtures.meeting(this.fixtures.member());
		ban(host);

		assertRejected(() -> this.meetingCreateService.create(new MeetingCreateCommand(host.getId(),
				sample.getPlace().getId(), sample.getCategory().getId(), "저녁", "모임", this.clock.now().plusDays(3), 4,
				JoinType.APPROVAL, ANYONE, 2, 20, 40, null, UUID.randomUUID().toString())), ErrorCode.BANNED_MEMBER);
	}

	@Test
	void 정지된_회원은_참가를_신청할_수_없다() {
		Member applicant = this.fixtures.member();
		Meeting meeting = this.fixtures.meeting(this.fixtures.member());
		ban(applicant);

		assertRejected(() -> this.participationApplyService.apply(applicant.getId(), meeting.getId()),
				ErrorCode.BANNED_MEMBER);
	}

	/** 취소와 수정은 남은 신청부터 따로 거절하므로, 그 앞에서도 탈퇴를 확인해야 한다 */
	@Test
	void 탈퇴한_방장이_취소하거나_수정해도_남은_신청을_거절하지_않는다() {
		Member host = this.fixtures.member();
		Meeting meeting = this.fixtures.meeting(host);
		Participation overdue = this.fixtures.requested(meeting, this.fixtures.member());
		this.clock.set(meeting.getCancelDeadlineAt());
		this.jdbcTemplate.update("update meeting set status = 'ENDED', ended_at = ? where id = ?",
				LocalDateTime.now(this.clock), meeting.getId());
		withdrawMember(host.getId());

		assertRejected(() -> this.meetingCancelService.cancel(host.getId(), meeting.getId()), ErrorCode.UNAUTHORIZED);
		assertThat(this.fixtures.find(Participation.class, overdue.getId()).isPending()).isTrue();

		assertRejected(() -> this.meetingEditService
			.edit(new MeetingEditCommand(host.getId(), meeting.getId(), meeting.getPlace().getId(),
					meeting.getCategory().getId(), "저녁", "모임", meeting.schedule(), 4, JoinType.APPROVAL, ANYONE, null)),
				ErrorCode.UNAUTHORIZED);
		assertThat(this.fixtures.find(Participation.class, overdue.getId()).isPending()).isTrue();
	}

	private void ban(Member member) {
		this.jdbcTemplate.update("update member set status = 'BANNED' where id = ?", member.getId());
	}

	private static void assertRejected(ThrowingCallable request, ErrorCode errorCode) {
		assertThatThrownBy(request).extracting("errorCode").isEqualTo(errorCode);
	}

}
