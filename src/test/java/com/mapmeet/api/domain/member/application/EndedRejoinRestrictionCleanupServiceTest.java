package com.mapmeet.api.domain.member.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import com.mapmeet.api.domain.member.domain.RejoinRestriction;
import com.mapmeet.api.domain.member.repository.RejoinRestrictionRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.transaction.support.TransactionOperations;

/** 한 건이 실패했을 때 나머지를 어떻게 하는지. 무엇을 지우는지는 스케줄러 테스트가 DB로 검사한다 */
@ExtendWith(OutputCaptureExtension.class)
class EndedRejoinRestrictionCleanupServiceTest {

	private static final String FAILING = "a".repeat(64);

	private static final String NEXT = "b".repeat(64);

	private final RejoinRestrictionRepository repository = mock(RejoinRestrictionRepository.class);

	private final EndedRejoinRestrictionCleanupService service = new EndedRejoinRestrictionCleanupService(
			Clock.system(ZoneId.of("Asia/Seoul")), this.repository, TransactionOperations.withoutTransaction());

	@Test
	void 잠금_때문에_실패하면_warn으로_남기고_나머지를_지운다(CapturedOutput output) {
		failWith(new CannotAcquireLockException("Deadlock"));

		assertThat(this.service.deleteEnded()).isEqualTo(1);
		assertThat(output).containsPattern("WARN.*재가입 제한 31").doesNotContain(FAILING);
	}

	@Test
	void 다시_해도_풀리지_않는_실패는_error로_남기고_나머지를_지운다(CapturedOutput output) {
		failWith(new IllegalStateException("버그"));

		assertThat(this.service.deleteEnded()).isEqualTo(1);
		assertThat(output).containsPattern("ERROR.*재가입 제한 31").doesNotContain(FAILING);
	}

	private void failWith(RuntimeException failure) {
		List<RejoinRestriction> ended = List.of(restriction(31, FAILING), restriction(32, NEXT));
		given(this.repository.findEnded(any())).willReturn(ended);
		given(this.repository.deleteEnded(eq(FAILING), any(LocalDateTime.class))).willThrow(failure);
		given(this.repository.deleteEnded(eq(NEXT), any(LocalDateTime.class))).willReturn(1);
	}

	private static RejoinRestriction restriction(long id, String ciHash) {
		RejoinRestriction restriction = mock(RejoinRestriction.class);
		given(restriction.getId()).willReturn(id);
		given(restriction.getCiHash()).willReturn(ciHash);

		return restriction;
	}

}
