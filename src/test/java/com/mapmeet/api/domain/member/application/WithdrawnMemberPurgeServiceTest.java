package com.mapmeet.api.domain.member.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.mock;

import java.time.Clock;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;

import com.mapmeet.api.domain.member.repository.WithdrawnMemberArchiveRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.dao.CannotAcquireLockException;

/**
 * 한 명을 파기하지 못했을 때. 실제 잠금 대기로 실패하고 다음 실행에서 처리되는 흐름은 WithdrawnMemberPurgeSchedulerTest가 맡는다
 */
@ExtendWith(OutputCaptureExtension.class)
class WithdrawnMemberPurgeServiceTest {

	private static final long FAILING = 31;

	private static final long NEXT = 32;

	private final MemberPurgeService memberPurgeService = mock(MemberPurgeService.class);

	private final MemberRecordPurger memberRecordPurger = mock(MemberRecordPurger.class);

	private final WithdrawnMemberArchiveRepository archiveRepository = mock(WithdrawnMemberArchiveRepository.class);

	private final WithdrawnMemberPurgeService service = new WithdrawnMemberPurgeService(
			Clock.system(ZoneId.of("Asia/Seoul")), this.memberRecordPurger, this.archiveRepository,
			this.memberPurgeService);

	@Test
	void 다시_해도_풀리지_않는_실패는_error로_남기고_다음_회원을_파기한다(CapturedOutput output) {
		failWith(new IllegalStateException("버그"));

		this.service.purgeDue();

		assertThat(output).containsPattern("ERROR.*회원 31").contains("IllegalStateException: 버그");
		then(this.memberPurgeService).should().purge(NEXT);
	}

	@Test
	void 잠금_때문에_실패하면_warn으로_남기고_다음_회원을_파기한다(CapturedOutput output) {
		failWith(new CannotAcquireLockException("Deadlock"));

		this.service.purgeDue();

		assertThat(output).containsPattern("WARN.*회원 31").doesNotContainPattern("ERROR.*회원 31");
		then(this.memberPurgeService).should().purge(NEXT);
	}

	private void failWith(RuntimeException failure) {
		given(this.archiveRepository.findMemberIdsToPurge(any())).willReturn(List.of(FAILING));
		given(this.memberRecordPurger.findWithdrawnMembersWithPurgeableReports()).willReturn(List.of(NEXT));
		given(this.archiveRepository.findArchivedIdsIn(any())).willReturn(Set.of());
		willThrow(failure).given(this.memberPurgeService).purge(FAILING);
	}

}
