package com.mapmeet.api.architecture;

import static com.tngtech.archunit.base.DescribedPredicate.describe;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.mapmeet.api.domain.meeting.application.ParticipationApplyService;
import com.mapmeet.api.domain.meeting.domain.Participation;
import com.tngtech.archunit.core.domain.JavaAccess;
import com.tngtech.archunit.core.domain.JavaMethod;
import com.tngtech.archunit.core.domain.JavaModifier;
import org.junit.jupiter.api.Test;

/**
 * 재신청 제한은 DB가 막지 않고 ParticipationApplyService만 검사한다. 다른 코드가 신청을 만들어 저장하면 거절된 회원도 다시 들어온다.
 * SQL로 참가 행을 직접 넣는 코드는 여기서 잡지 못하므로 리뷰로 지킨다.
 */
class ParticipationRequestRuleTest {

	@Test
	void 참가_신청은_신청_서비스만_만든다() {
		noClasses().that()
			.doNotBelongToAnyOf(ParticipationApplyService.class)
			.should()
			.accessTargetWhere(
					describe("방장 행이 아닌 참가를 만드는 메서드", ParticipationRequestRuleTest::createsParticipationExceptHost))
			.check(ProductionClasses.ALL);
	}

	/** 이름을 바꾸거나 새로 만든 메서드도 걸리도록, 허용하는 host만 이름으로 뺀다 */
	private static boolean createsParticipationExceptHost(JavaAccess<?> access) {
		return access.getTargetOwner().isEquivalentTo(Participation.class)
				&& access.getTarget().resolveMember().orElse(null) instanceof JavaMethod method
				&& method.getModifiers().contains(JavaModifier.STATIC)
				&& method.getRawReturnType().isEquivalentTo(Participation.class) && !method.getName().equals("host");
	}

}
