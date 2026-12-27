package com.mapmeet.api.domain.meeting.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;

import com.mapmeet.api.domain.member.domain.Member;
import org.junit.jupiter.api.Test;

/** 방장의 승인·거절. 승인 대기인 신청만 결정할 수 있고, 결정하면 상태와 시각이 남는다 */
class ParticipationDecisionTest {

	private static final LocalDateTime NOW = LocalDateTime.of(2027, 1, 4, 10, 0);

	@Test
	void 승인제_모임에_신청하면_승인_대기이고_바로_입장_모임이면_아니다() {
		assertThat(request(JoinType.APPROVAL).isPending()).isTrue();
		assertThat(request(JoinType.INSTANT).isPending()).isFalse();
	}

	@Test
	void 승인하면_승인_상태가_되고_결정_시각이_남는다() {
		Participation participation = request(JoinType.APPROVAL);

		participation.approve(NOW);

		assertThat(participation.getStatus()).isEqualTo(ParticipationStatus.APPROVED);
		assertThat(participation.getDecidedAt()).isEqualTo(NOW);
		assertThat(participation.isPending()).isFalse();
	}

	@Test
	void 거절하면_거절_상태가_되고_결정_시각이_남으며_자동_거절은_아니다() {
		Participation participation = request(JoinType.APPROVAL);

		participation.reject(NOW);

		assertThat(participation.getStatus()).isEqualTo(ParticipationStatus.REJECTED);
		assertThat(participation.getDecidedAt()).isEqualTo(NOW);
		assertThat(participation.isAutoRejected()).isFalse();
		assertThat(participation.isPending()).isFalse();
	}

	private static Participation request(JoinType joinType) {
		return Participation.request(Meeting.builder().joinType(joinType).build(), Member.builder().build());
	}

}
