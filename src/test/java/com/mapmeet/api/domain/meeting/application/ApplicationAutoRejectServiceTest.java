package com.mapmeet.api.domain.meeting.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.mock;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.stream.Stream;

import com.mapmeet.api.domain.meeting.domain.OverdueApplication;
import com.mapmeet.api.domain.meeting.repository.ParticipationRepository;
import com.mapmeet.api.global.error.ApiException;
import com.mapmeet.api.global.error.ErrorCode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.dao.CannotAcquireLockException;

/**
 * 신청 하나를 거절하지 못했을 때. 실제 잠금 대기로 실패하고 다음 실행에서 처리되는 흐름은 ApplicationAutoRejectSchedulerTest가
 * 맡는다
 */
@ExtendWith(OutputCaptureExtension.class)
class ApplicationAutoRejectServiceTest {

	private static final OverdueApplication FAILING = new OverdueApplication(11, 1, 5);

	private static final OverdueApplication NEXT = new OverdueApplication(12, 2, 5);

	private final OverdueApplicationRejectService rejectService = mock(OverdueApplicationRejectService.class);

	private final ParticipationRepository participationRepository = mock(ParticipationRepository.class);

	private final ApplicationAutoRejectService service = new ApplicationAutoRejectService(
			Clock.system(ZoneId.of("Asia/Seoul")), this.rejectService, this.participationRepository);

	@Test
	void 다시_해도_풀리지_않는_실패는_error로_남기고_다음_신청을_거절한다(CapturedOutput output) {
		failWith(new IllegalStateException("버그"));

		this.service.rejectOverdue();

		assertThat(output).containsPattern("ERROR.*신청 11").contains("IllegalStateException: 버그");
		then(this.rejectService).should().reject(eq(NEXT), any(LocalDateTime.class));
	}

	@ParameterizedTest
	@MethodSource("retryableFailures")
	void 잠금_때문에_실패하면_warn으로_남기고_다음_신청을_거절한다(RuntimeException failure, CapturedOutput output) {
		failWith(failure);

		this.service.rejectOverdue();

		assertThat(output).containsPattern("WARN.*신청 11").doesNotContainPattern("ERROR.*신청 11");
		then(this.rejectService).should().reject(eq(NEXT), any(LocalDateTime.class));
	}

	/** 잠금 대기 3초 초과(MemberLock·MeetingLock이 바꾼 것)와, 저장하다 난 교착 */
	static Stream<RuntimeException> retryableFailures() {
		return Stream.of(new ApiException(ErrorCode.REQUEST_IN_PROGRESS), new CannotAcquireLockException("Deadlock"));
	}

	private void failWith(RuntimeException failure) {
		given(this.participationRepository.findOverdueApplications(any())).willReturn(List.of(FAILING, NEXT));
		willThrow(failure).given(this.rejectService).reject(eq(FAILING), any(LocalDateTime.class));
	}

}
