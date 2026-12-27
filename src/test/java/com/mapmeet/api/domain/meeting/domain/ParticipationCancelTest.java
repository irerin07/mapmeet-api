package com.mapmeet.api.domain.meeting.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;

import com.mapmeet.api.domain.member.domain.Member;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** 참가 취소. 신청 마감(= 취소 기한) 시각부터 취소하면 늦은 취소다 */
class ParticipationCancelTest {

	private static final LocalDateTime MEET_AT = LocalDateTime.of(2027, 1, 10, 19, 0);

	/** 신청 마감은 집합 2시간 전인 17:00 */
	@ParameterizedTest
	@CsvSource({ "APPROVAL, 2027-01-10T16:59:59, false", "INSTANT, 2027-01-10T16:59:59, false",
			"INSTANT, 2027-01-10T17:00:00, true" })
	void 취소하면_취소_상태와_시각이_남고_신청_마감_시각부터는_늦은_취소다(JoinType joinType, LocalDateTime now, boolean late) {
		Participation participation = Participation.request(meeting(joinType), Member.builder().build());

		participation.cancel(now);

		assertThat(participation.getStatus()).isEqualTo(ParticipationStatus.CANCELED);
		assertThat(participation.getCanceledAt()).isEqualTo(now);
		assertThat(participation.isLateCancel()).isEqualTo(late);
	}

	/** 19:00 집합이면 18:50이 되는 순간부터 취소할 수 없다 */
	@ParameterizedTest
	@CsvSource({ "2027-01-10T18:49:59, true", "2027-01-10T18:50:00, false" })
	void 참가_취소는_집합_10분_전이_되기_전까지만_할_수_있다(LocalDateTime now, boolean cancelable) {
		assertThat(meeting(JoinType.APPROVAL).isParticipationCancelableAt(now)).isEqualTo(cancelable);
	}

	private static Meeting meeting(JoinType joinType) {
		return Meeting.builder().meetAt(MEET_AT).joinType(joinType).cancelDeadlineAt(MEET_AT.minusHours(2)).build();
	}

}
