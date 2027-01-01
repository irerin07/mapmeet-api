package com.mapmeet.api.domain.meeting.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** 취소 요청의 표 세기. 대상은 방장을 뺀 승인된 참가자다 */
class CancelTallyTest {

	@ParameterizedTest(name = "대상 {0}명, 동의 {1}, 반대 {2} → {3}")
	@CsvSource({
			// 동의가 과반이 되면 나머지를 기다리지 않는다
			"1, 1, 0, APPROVED", "3, 2, 0, APPROVED", "4, 3, 0, APPROVED", "998, 500, 0, APPROVED",
			// 반대가 과반이 되면 바로 거절된다
			"1, 0, 1, REJECTED", "3, 0, 2, REJECTED", "4, 0, 3, REJECTED",
			// 정확히 절반은 과반이 아니다
			"2, 1, 0, PENDING", "4, 2, 0, PENDING", "4, 0, 2, PENDING", "4, 2, 1, PENDING", "998, 499, 0, PENDING",
			// 모두 투표했는데 동수면 과반이 동의하지 않은 것이다
			"2, 1, 1, REJECTED", "4, 2, 2, REJECTED",
			// 아무도 투표하지 않았다
			"3, 0, 0, PENDING",
			// 참가자가 모두 나갔다. 방장은 참가자 없는 모임으로 취소한다
			"0, 0, 0, REJECTED" })
	void 과반수로_판정한다(long eligible, long agreed, long disagreed, CancelRequestStatus expected) {
		assertThat(new CancelTally(eligible, agreed, disagreed).result()).isEqualTo(expected);
	}

}
