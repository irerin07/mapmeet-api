package com.mapmeet.api.domain.meeting.repository;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.support.RepositoryTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;

/** 한 회원은 한 모임에 진행 중(승인 대기·승인) 신청을 하나만 가진다. 동시에 신청해도 uk_participation_active가 막는다 */
class ParticipationActiveConstraintTest extends RepositoryTestSupport {

	@Autowired
	ParticipationRepository participationRepository;

	private Meeting meeting;

	private Member member;

	@BeforeEach
	void openMeeting() {
		this.meeting = fixtures.meeting(fixtures.member());
		this.member = fixtures.member();
	}

	@Test
	void 승인을_기다리는_신청이_있으면_또_신청할_때_DB가_거부한다() {
		fixtures.requested(this.meeting, this.member);

		assertThatThrownBy(() -> fixtures.requested(this.meeting, this.member))
			.hasStackTraceContaining("uk_participation_active");
	}

	@Test
	void 승인된_참가가_있어도_또_신청할_때_DB가_거부한다() {
		fixtures.approved(this.meeting, this.member);

		assertThatThrownBy(() -> fixtures.requested(this.meeting, this.member))
			.hasStackTraceContaining("uk_participation_active");
	}

	@Test
	void 취소하거나_거절된_신청은_몇_건이든_새_신청을_막지_않는다() {
		assertThatCode(() -> {
			this.participationRepository.cancelPending(requested(), clock.now());
			this.participationRepository.cancelPending(requested(), clock.now());
			this.participationRepository.rejectPending(requested(), clock.now());
			requested();
		}).doesNotThrowAnyException();
	}

	@Test
	void 모임이_다르거나_회원이_다르면_막지_않는다() {
		fixtures.requested(this.meeting, this.member);

		assertThatCode(() -> {
			fixtures.requested(fixtures.meeting(fixtures.member()), this.member);
			fixtures.requested(this.meeting, fixtures.member());
		}).doesNotThrowAnyException();
	}

	private long requested() {
		return fixtures.requested(this.meeting, this.member).getId();
	}

}
