package com.mapmeet.api.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.tngtech.archunit.core.domain.Dependency;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import org.junit.jupiter.api.Test;

import org.springframework.stereotype.Service;

/**
 * 레이어를 건너뛰지 않는다: Controller(api)·Scheduler(scheduler) → Service(application) →
 * Repository. 기본 패키지가 com.mapmeet.api라서 "..api.."로 쓰면 모든 클래스가 걸리므로 도메인 아래 계층을 정확히 지정한다.
 */
class LayerDependencyTest {

	private static final String API = "com.mapmeet.api.domain.*.api..";

	private static final String APPLICATION = "com.mapmeet.api.domain.*.application..";

	private static final String DOMAIN = "com.mapmeet.api.domain.*.domain..";

	private static final String REPOSITORY = "com.mapmeet.api.domain.*.repository..";

	private static final String INFRA = "com.mapmeet.api.domain.*.infra..";

	private static final String SCHEDULER = "com.mapmeet.api.domain.*.scheduler..";

	private static final Pattern DOMAIN_PACKAGE = Pattern.compile("com\\.mapmeet\\.api\\.domain\\.(\\w+)(\\..*)?");

	private static final Pattern REPOSITORY_PACKAGE = Pattern
		.compile("com\\.mapmeet\\.api\\.domain\\.(\\w+)\\.repository(\\..*)?");

	@Test
	void 컨트롤러는_리포지토리를_직접_쓰지_않고_서비스를_거친다() {
		noClasses().that()
			.resideInAPackage(API)
			.should()
			.dependOnClassesThat()
			.resideInAPackage(REPOSITORY)
			.check(ProductionClasses.ALL);
	}

	@Test
	void 컨트롤러는_외부_연동_구현체를_직접_쓰지_않고_서비스를_거친다() {
		noClasses().that()
			.resideInAPackage(API)
			.should()
			.dependOnClassesThat()
			.resideInAPackage(INFRA)
			.check(ProductionClasses.ALL);
	}

	@Test
	void 서비스는_컨트롤러와_외부_연동_구현체를_모른다() {
		noClasses().that()
			.resideInAPackage(APPLICATION)
			.should()
			.dependOnClassesThat()
			.resideInAnyPackage(API, INFRA)
			.check(ProductionClasses.ALL);
	}

	@Test
	void 서비스는_다른_도메인의_리포지토리를_직접_쓰지_않고_그_도메인의_서비스를_거친다() {
		classes().that()
			.resideInAPackage(APPLICATION)
			.should(notUseRepositoriesOfOtherDomains())
			.check(ProductionClasses.ALL);
	}

	@Test
	void 리포지토리와_외부_연동_구현체도_다른_도메인의_리포지토리를_쓰지_않는다() {
		classes().that()
			.resideInAnyPackage(REPOSITORY, INFRA)
			.should(notUseRepositoriesOfOtherDomains())
			.check(ProductionClasses.ALL);
	}

	@Test
	void 서비스는_다른_도메인의_서비스를_부르지_않고_입구를_거친다() {
		classes().that()
			.resideInAPackage(APPLICATION)
			.should(notUseServicesOfOtherDomains())
			.check(ProductionClasses.ALL);
	}

	@Test
	void 리포지토리는_리포지토리와_도메인만_안다() {
		noClasses().that()
			.resideInAPackage(REPOSITORY)
			.should()
			.dependOnClassesThat()
			.resideInAnyPackage(API, APPLICATION, INFRA)
			.check(ProductionClasses.ALL);
	}

	@Test
	void 도메인은_다른_계층을_모른다() {
		noClasses().that()
			.resideInAPackage(DOMAIN)
			.should()
			.dependOnClassesThat()
			.resideInAnyPackage(API, APPLICATION, REPOSITORY, INFRA)
			.check(ProductionClasses.ALL);
	}

	@Test
	void 외부_연동_구현체는_컨트롤러를_모른다() {
		noClasses().that()
			.resideInAPackage(INFRA)
			.should()
			.dependOnClassesThat()
			.resideInAPackage(API)
			.check(ProductionClasses.ALL);
	}

	@Test
	void 스케줄러는_컨트롤러처럼_서비스만_부른다() {
		noClasses().that()
			.resideInAPackage(SCHEDULER)
			.should()
			.dependOnClassesThat()
			.resideInAnyPackage(API, REPOSITORY, INFRA)
			.check(ProductionClasses.ALL);
	}

	@Test
	void 다른_계층은_스케줄러를_모른다() {
		noClasses().that()
			.resideInAnyPackage(API, APPLICATION, DOMAIN, REPOSITORY, INFRA)
			.should()
			.dependOnClassesThat()
			.resideInAPackage(SCHEDULER)
			.check(ProductionClasses.ALL);
	}

	@Test
	void 공통_모듈은_도메인을_모른다() {
		noClasses().that()
			.resideInAPackage("com.mapmeet.api.global..")
			.should()
			.dependOnClassesThat()
			.resideInAPackage("com.mapmeet.api.domain..")
			.check(ProductionClasses.ALL);
	}

	/**
	 * "쓸 수 있는 회원·장소" 같은 판단과 그 예외 처리는 그 도메인 안에 둔다. 다른 도메인의 데이터는 그 도메인 application의 입구(예:
	 * MemberLock, PlaceReader)로만 얻는다.
	 */
	private static ArchCondition<JavaClass> notUseRepositoriesOfOtherDomains() {
		return new ArchCondition<>("다른 도메인의 리포지토리를 쓰지 않는다") {

			@Override
			public void check(JavaClass service, ConditionEvents events) {
				String ownDomain = domainOf(service.getPackageName());
				for (Dependency dependency : service.getDirectDependenciesFromSelf()) {
					Matcher repository = REPOSITORY_PACKAGE.matcher(dependency.getTargetClass().getPackageName());
					if (repository.matches() && !repository.group(1).equals(ownDomain)) {
						events.add(SimpleConditionEvent.violated(dependency, dependency.getDescription()));
					}
				}
			}

		};
	}

	/**
	 * 도메인 서비스끼리 서로 부르면 순환이 생긴다. 다른 도메인에는 입구(@Component인 MemberLock, PlaceReader 등)만 열어 둔다
	 */
	private static ArchCondition<JavaClass> notUseServicesOfOtherDomains() {
		return new ArchCondition<>("다른 도메인의 @Service를 쓰지 않는다") {

			@Override
			public void check(JavaClass service, ConditionEvents events) {
				String ownDomain = domainOf(service.getPackageName());
				for (Dependency dependency : service.getDirectDependenciesFromSelf()) {
					JavaClass target = dependency.getTargetClass();
					if (target.isAnnotatedWith(Service.class) && !domainOf(target.getPackageName()).equals(ownDomain)) {
						events.add(SimpleConditionEvent.violated(dependency, dependency.getDescription()));
					}
				}
			}

		};
	}

	private static String domainOf(String packageName) {
		Matcher domain = DOMAIN_PACKAGE.matcher(packageName);
		return domain.matches() ? domain.group(1) : "";
	}

}
