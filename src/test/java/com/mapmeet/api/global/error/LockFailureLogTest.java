package com.mapmeet.api.global.error;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.dao.CannotAcquireLockException;

/** 교착은 409로 나가 오류 응답만 봐서는 알 수 없다. 잠금 순서가 잘못된 코드가 생기면 로그로 찾는다 */
@ExtendWith(OutputCaptureExtension.class)
class LockFailureLogTest {

	@Test
	void 예상_못_한_잠금_실패는_원인과_함께_로그에_남긴다(CapturedOutput output) {
		new GlobalExceptionHandler().handleLockFailure(new CannotAcquireLockException("Deadlock found"));

		assertThat(output).contains("WARN").contains("Deadlock found");
	}

}
