package com.mapmeet.api.domain.meeting.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.support.RepositoryTestSupport;
import org.junit.jupiter.api.Test;

/**
 * 출석 값. 체크인 마감까지 방장이 한 번도 체크인(QR 띄우기)하지 않은 모임의 승인된 참가자는 HOST_ABSENT(방장 불참)로 기록한다. 참석 횟수에도
 * 노쇼에도 세지 않는다.
 */
class ParticipationAttendanceTest extends RepositoryTestSupport {

	@Test
	void 참가_행의_출석을_방장_불참으로_저장하고_읽는다() {
		Member host = fixtures.member();
		Meeting meeting = fixtures.meeting(host);
		Participation participation = fixtures.approved(meeting, fixtures.member());
		em.createNativeQuery("update participation set attendance = 'HOST_ABSENT' where id = :id")
			.setParameter("id", participation.getId())
			.executeUpdate();
		flushAndClear();

		Participation found = em.find(Participation.class, participation.getId());

		assertThat(found.getAttendance().name()).isEqualTo("HOST_ABSENT");
	}

}
