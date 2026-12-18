package com.mapmeet.api.support;

import static org.assertj.core.api.Assertions.assertThat;

import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.meeting.domain.QMeeting;
import com.querydsl.jpa.impl.JPAQueryFactory;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;

/** 리포지토리 테스트 하네스: 픽스처가 테스트 트랜잭션에 합류하고 Querydsl을 쓸 수 있다 */
class RepositoryHarnessTest extends RepositoryTestSupport {

	@Autowired
	JPAQueryFactory queryFactory;

	@Test
	void 픽스처는_테스트_트랜잭션_안에서_Querydsl로_조회된다() {
		Meeting meeting = this.fixtures.meeting(this.fixtures.member());
		this.fixtures.approved(meeting, this.fixtures.member());
		flushAndClear();

		QMeeting m = QMeeting.meeting;
		Integer approvedCount = this.queryFactory.select(m.approvedCount)
			.from(m)
			.where(m.id.eq(meeting.getId()))
			.fetchOne();
		assertThat(approvedCount).isEqualTo(2);
	}

}
