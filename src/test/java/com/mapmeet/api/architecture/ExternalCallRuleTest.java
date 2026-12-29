package com.mapmeet.api.architecture;

import static com.tngtech.archunit.base.DescribedPredicate.describe;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaMethodCall;
import org.junit.jupiter.api.Test;

import org.springframework.transaction.annotation.Transactional;

/**
 * 외부 호출은 트랜잭션 밖에서 끝낸다. 안에서 부르면 응답을 기다리는 동안 DB 연결을 쥐어, 상관없는 API까지 연결을 기다린다.
 * {@code @Transactional} 메서드가 직접 부르는 것만 찾는다. 다른 메서드를 거치거나 {@code TransactionOperations}로
 * 연 트랜잭션 안에서 부르는 것은 리뷰로 지킨다.
 */
class ExternalCallRuleTest {

	@Test
	void 트랜잭션_안에서_외부_연동을_부르지_않는다() {
		noClasses().should()
			.callMethodWhere(describe("트랜잭션을 건 메서드에서 외부 연동 인터페이스를 부름",
					(JavaMethodCall call) -> isTransactional(call) && isExternal(call.getTargetOwner())))
			.check(ProductionClasses.ALL);
	}

	private static boolean isTransactional(JavaMethodCall call) {
		return call.getOrigin().isAnnotatedWith(Transactional.class)
				|| call.getOriginOwner().isAnnotatedWith(Transactional.class);
	}

	/** application에 있고 infra가 구현하는 인터페이스 (예: IdentityVerificationClient) */
	private static boolean isExternal(JavaClass target) {
		return target.isInterface() && target.getPackageName().contains(".application")
				&& target.getAllSubclasses().stream().anyMatch((type) -> type.getPackageName().contains(".infra"));
	}

}
