package com.mapmeet.api.architecture;

import static com.tngtech.archunit.base.DescribedPredicate.describe;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.mapmeet.api.domain.meeting.application.ParticipationApplyService;
import com.mapmeet.api.domain.meeting.domain.Participation;
import com.tngtech.archunit.core.domain.JavaAccess;
import org.junit.jupiter.api.Test;

/**
 * 재신청 제한은 DB가 막지 않고 ParticipationApplyService만 검사한다. 다른 코드가 신청을 만들어 저장하면 거절된 회원도 다시 들어온다.
 */
class ParticipationRequestRuleTest {

	@Test
	void 참가_신청은_신청_서비스만_만든다() {
		noClasses().that()
			.doNotBelongToAnyOf(ParticipationApplyService.class)
			.should()
			.accessTargetWhere(describe("Participation.request",
					(JavaAccess<?> access) -> access.getTargetOwner().isEquivalentTo(Participation.class)
							&& access.getTarget().getName().equals("request")))
			.check(ProductionClasses.ALL);
	}

}
