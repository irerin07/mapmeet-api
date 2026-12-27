package com.mapmeet.api.global.error;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.dao.CannotAcquireLockException;

/** 커밋하거나 저장하다 난 교착은 로그로 찾는다. MemberLock·MeetingLock 안에서 난 교착은 거기서 409로 바뀌어 남지 않는다 */
@ExtendWith(OutputCaptureExtension.class)
class LockFailureLogTest {

	@Test
	void 예상_못_한_잠금_실패는_원인과_함께_로그에_남긴다(CapturedOutput output) {
		new GlobalExceptionHandler().handleLockFailure(new CannotAcquireLockException("Deadlock found"));

		assertThat(output).contains("WARN").contains("Deadlock found");
	}

}
