package com.mapmeet.api.domain.meeting.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;

import com.mapmeet.api.domain.member.domain.Member;
import org.junit.jupiter.api.Test;

/** 신청 마감 때까지 승인받지 못한 신청의 자동 거절. 방장의 거절과 달리 재신청을 막지 않으므로 구분해 남긴다 */
class ParticipationAutoRejectTest {

	private static final LocalDateTime NOW = LocalDateTime.of(2027, 1, 4, 17, 0);

	@Test
	void 자동_거절하면_거절_상태가_되고_자동_거절_표시와_결정_시각이_남는다() {
		Participation participation = Participation.request(Meeting.builder().joinType(JoinType.APPROVAL).build(),
				Member.builder().build());

		participation.rejectAutomatically(NOW);

		assertThat(participation.getStatus()).isEqualTo(ParticipationStatus.REJECTED);
		assertThat(participation.isAutoRejected()).isTrue();
		assertThat(participation.getDecidedAt()).isEqualTo(NOW);
	}

}
