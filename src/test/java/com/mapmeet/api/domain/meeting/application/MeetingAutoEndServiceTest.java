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

import com.mapmeet.api.domain.meeting.repository.MeetingRepository;
import com.mapmeet.api.global.error.ApiException;
import com.mapmeet.api.global.error.ErrorCode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.dao.CannotAcquireLockException;

/** 모임 하나를 종료하지 못했을 때. 실제 잠금 대기로 실패하고 다음 실행에서 처리되는 흐름은 MeetingAutoEndSchedulerTest가 맡는다 */
@ExtendWith(OutputCaptureExtension.class)
class MeetingAutoEndServiceTest {

	private static final long FAILING = 21;

	private static final long NEXT = 22;

	private final MeetingEndService endService = mock(MeetingEndService.class);

	private final MeetingRepository meetingRepository = mock(MeetingRepository.class);

	private final MeetingAutoEndService service = new MeetingAutoEndService(Clock.system(ZoneId.of("Asia/Seoul")),
			this.endService, this.meetingRepository);

	@Test
	void 다시_해도_풀리지_않는_실패는_error로_남기고_다음_모임을_종료한다(CapturedOutput output) {
		failWith(new IllegalStateException("버그"));

		this.service.endOverdue();

		assertThat(output).containsPattern("ERROR.*모임 21").contains("IllegalStateException: 버그");
		then(this.endService).should().endAutomatically(eq(NEXT), any(LocalDateTime.class));
	}

	@Test
	void 잠금_때문에_실패하면_warn으로_남기고_다음_모임을_종료한다(CapturedOutput output) {
		failWith(new ApiException(ErrorCode.REQUEST_IN_PROGRESS));

		this.service.endOverdue();

		assertThat(output).containsPattern("WARN.*모임 21").doesNotContainPattern("ERROR.*모임 21");
		then(this.endService).should().endAutomatically(eq(NEXT), any(LocalDateTime.class));
	}

	/** 저장하다 난 교착은 ApiException으로 바뀌지 않고 그대로 온다 */
	@Test
	void 교착으로_실패하면_warn으로_남긴다(CapturedOutput output) {
		failWith(new CannotAcquireLockException("Deadlock"));

		this.service.endOverdue();

		assertThat(output).containsPattern("WARN.*모임 21").doesNotContainPattern("ERROR.*모임 21");
	}

	@Test
	void 잠금_실패가_아닌_ApiException은_error로_남긴다(CapturedOutput output) {
		failWith(new ApiException(ErrorCode.MEETING_NOT_FOUND));

		this.service.endOverdue();

		assertThat(output).containsPattern("ERROR.*모임 21");
	}

	private void failWith(RuntimeException failure) {
		given(this.meetingRepository.findIdsToEndAutomatically(any())).willReturn(List.of(FAILING, NEXT));
		willThrow(failure).given(this.endService).endAutomatically(eq(FAILING), any(LocalDateTime.class));
	}

}
