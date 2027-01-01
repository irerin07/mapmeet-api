package com.mapmeet.api.domain.meeting.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** 취소 요청이 끝나는 시각과, 그때까지 응답하지 않은 참가자를 세는 방법 (2027-01-01 결정) */
class CancelRequestTest {

	private static final LocalDateTime MEET_AT = LocalDateTime.of(2027, 1, 6, 19, 0);

	@ParameterizedTest(name = "{0}에 요청하면 {1}에 끝난다")
	@CsvSource({ "2027-01-06T10:00, 2027-01-06T12:00", "2027-01-06T16:50, 2027-01-06T18:50",
			"2027-01-06T16:50:01, 2027-01-06T19:00", "2027-01-06T17:00, 2027-01-06T19:00",
			"2027-01-06T18:59, 2027-01-06T19:00" })
	void 요청은_2시간_뒤에_끝나고_끝날_때가_집합_10분_전을_넘기면_집합_시각에_끝난다(LocalDateTime requestedAt, LocalDateTime expiresAt) {
		assertThat(requestedAt(requestedAt).getExpiresAt()).isEqualTo(expiresAt);
	}

	@Test
	void 끝나는_시각_전에는_무응답을_기다리고_그_시각부터_동의로_센다() {
		LocalDateTime requestedAt = MEET_AT.minusHours(5);
		CancelTally oneDisagreed = new CancelTally(3, 0, 1);

		CancelRequest before = requestedAt(requestedAt);
		before.settle(oneDisagreed, requestedAt.plusHours(2).minusSeconds(1));
		assertThat(before.getStatus()).isEqualTo(CancelRequestStatus.PENDING);
		assertThat(before.getResolvedAt()).isNull();

		CancelRequest expired = requestedAt(requestedAt);
		expired.settle(oneDisagreed, requestedAt.plusHours(2));
		assertThat(expired.getStatus()).isEqualTo(CancelRequestStatus.APPROVED);
		assertThat(expired.getResolvedAt()).isEqualTo(requestedAt.plusHours(2));
	}

	@Test
	void 무응답을_동의로_세어도_과반이_안_되면_거절된다() {
		LocalDateTime requestedAt = MEET_AT.minusHours(5);
		CancelRequest request = requestedAt(requestedAt);

		request.settle(new CancelTally(4, 0, 2), requestedAt.plusHours(2));

		assertThat(request.getStatus()).isEqualTo(CancelRequestStatus.REJECTED);
	}

	/** 오지 않은 방장이 무응답을 모아 취소하고 노쇼를 피하지 못하게 한다 */
	@Test
	void 집합_시각에_끝나는_요청은_무응답을_동의로_세지_않고_거절된다() {
		CancelRequest request = requestedAt(MEET_AT.minusHours(2));

		request.settle(new CancelTally(3, 1, 0), MEET_AT);

		assertThat(request.getStatus()).isEqualTo(CancelRequestStatus.REJECTED);
	}

	/** 끝내는 작업이 늦게 돌아도, 모이기로 한 시각이 된 모임을 무응답으로 취소하지 않는다 */
	@Test
	void 집합_시각_전에_끝난_요청도_집합_시각이_되도록_결론이_안_났으면_거절된다() {
		LocalDateTime requestedAt = MEET_AT.minusHours(2).minusMinutes(10);

		CancelRequest before = requestedAt(requestedAt);
		before.settle(new CancelTally(3, 1, 0), MEET_AT.minusSeconds(1));
		assertThat(before.getStatus()).isEqualTo(CancelRequestStatus.APPROVED);

		CancelRequest late = requestedAt(requestedAt);
		late.settle(new CancelTally(3, 1, 0), MEET_AT);
		assertThat(late.getStatus()).isEqualTo(CancelRequestStatus.REJECTED);
	}

	/** 끝내는 작업이 집합 시각에야 돌아 안내와 다르게 거절되는 일이 없도록 10분을 남긴다 */
	@Test
	void 무응답은_집합_2시간_10분_전까지_한_요청에서만_동의로_센다() {
		assertThat(requestedAt(MEET_AT.minusHours(2).minusMinutes(10)).countsSilenceAsAgreement()).isTrue();
		assertThat(requestedAt(MEET_AT.minusHours(2).minusMinutes(10).plusSeconds(1)).countsSilenceAsAgreement())
			.isFalse();
	}

	@Test
	void 집합_시각에_끝나는_요청도_그_전에_과반이_동의하면_승인된다() {
		LocalDateTime now = MEET_AT.minusMinutes(1);
		CancelRequest request = requestedAt(MEET_AT.minusMinutes(30));

		request.settle(new CancelTally(3, 2, 0), now);

		assertThat(request.getStatus()).isEqualTo(CancelRequestStatus.APPROVED);
		assertThat(request.getResolvedAt()).isEqualTo(now);
	}

	private static CancelRequest requestedAt(LocalDateTime now) {
		return CancelRequest.open(Meeting.builder().meetAt(MEET_AT).build(), "개인 사정", now);
	}

}
