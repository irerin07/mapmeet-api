package com.mapmeet.api.architecture;

import static com.tngtech.archunit.base.DescribedPredicate.describe;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.domain.JavaAccess;
import org.junit.jupiter.api.Test;

/**
 * 상태 판단은 엔티티에 둔다. 서비스가 상태 값(이름이 Status로 끝나는 enum)을 직접 비교하면 같은 판단이 서비스마다 흩어진다. 서비스는
 * member.isBanned()처럼 엔티티 메서드를 부른다.
 */
class StatusJudgmentRuleTest {

	@Test
	void 서비스는_상태_값을_직접_비교하지_않고_엔티티에_묻는다() {
		noClasses().that()
			.resideInAPackage("com.mapmeet.api.domain.*.application..")
			.should()
			.accessTargetWhere(describe("상태 enum 상수",
					(JavaAccess<?> access) -> access.getTargetOwner().isEnum()
							&& access.getTargetOwner().getSimpleName().endsWith("Status")))
			.check(ProductionClasses.ALL);
	}

}
