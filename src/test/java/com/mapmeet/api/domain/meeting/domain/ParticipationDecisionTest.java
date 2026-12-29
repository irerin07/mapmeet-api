package com.mapmeet.api.domain.meeting.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.mapmeet.api.domain.member.domain.Member;
import org.junit.jupiter.api.Test;

/** 방장의 결정을 기다리는 신청인지. 결정하고 난 결과는 ParticipationDecisionRepositoryTest가 맡는다 */
class ParticipationDecisionTest {

	@Test
	void 승인제_모임에_신청하면_승인_대기이고_바로_입장_모임이면_아니다() {
		assertThat(request(JoinType.APPROVAL).isPending()).isTrue();
		assertThat(request(JoinType.INSTANT).isPending()).isFalse();
	}

	private static Participation request(JoinType joinType) {
		return Participation.request(Meeting.builder().joinType(joinType).build(), Member.builder().build());
	}

}
