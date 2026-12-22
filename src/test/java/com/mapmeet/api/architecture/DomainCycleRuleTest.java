package com.mapmeet.api.architecture;

import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import org.junit.jupiter.api.Test;

/** 두 도메인이 서로를 참조하면 하나만 따로 고칠 수 없다. 여러 도메인이 같이 쓰는 값은 global.common에 둔다 */
class DomainCycleRuleTest {

	@Test
	void 도메인끼리_서로_돌아가며_참조하지_않는다() {
		slices().matching("com.mapmeet.api.domain.(*)..").should().beFreeOfCycles().check(ProductionClasses.ALL);
	}

}
