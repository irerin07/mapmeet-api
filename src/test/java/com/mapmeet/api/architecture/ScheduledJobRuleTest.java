package com.mapmeet.api.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import com.tngtech.archunit.core.domain.JavaMethod;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.junit.jupiter.api.Test;

import org.springframework.scheduling.annotation.Scheduled;

/** 서버가 여러 대여도 주기 작업은 한 서버에서만 돈다. 이름이 같은 잠금을 두 작업이 나눠 쓰면 한쪽이 조용히 건너뛴다 */
class ScheduledJobRuleTest {

	private static final List<JavaMethod> JOBS = ProductionClasses.ALL.stream()
		.flatMap((type) -> type.getMethods().stream())
		.filter((method) -> method.isAnnotatedWith(Scheduled.class))
		.toList();

	@Test
	void 주기_작업은_서울_시간대로_돌고_잠금을_건다() {
		assertThat(JOBS).isNotEmpty().allSatisfy((job) -> {
			assertThat(job.getAnnotationOfType(Scheduled.class).zone()).isEqualTo("Asia/Seoul");
			assertThat(job.isAnnotatedWith(SchedulerLock.class)).isTrue();
		});
	}

	@Test
	void 주기_작업의_잠금_이름은_겹치지_않는다() {
		assertThat(JOBS).extracting((job) -> job.getAnnotationOfType(SchedulerLock.class).name())
			.doesNotHaveDuplicates();
	}

}
