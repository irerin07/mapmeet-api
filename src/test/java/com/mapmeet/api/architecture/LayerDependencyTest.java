package com.mapmeet.api.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * 레이어를 건너뛰지 않는다: Controller(api) → Service(application) → Repository. 기본 패키지가
 * com.mapmeet.api라서 "..api.."로 쓰면 모든 클래스가 걸리므로 도메인 아래 계층을 정확히 지정한다.
 */
class LayerDependencyTest {

	private static final String API = "com.mapmeet.api.domain.*.api..";

	private static final String APPLICATION = "com.mapmeet.api.domain.*.application..";

	private static final String DOMAIN = "com.mapmeet.api.domain.*.domain..";

	private static final String REPOSITORY = "com.mapmeet.api.domain.*.repository..";

	private static final String INFRA = "com.mapmeet.api.domain.*.infra..";

	private static JavaClasses classes;

	@BeforeAll
	static void importClasses() {
		classes = new ClassFileImporter().withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
			.importPackages("com.mapmeet.api");
	}

	@Test
	void 컨트롤러는_리포지토리를_직접_쓰지_않고_서비스를_거친다() {
		noClasses().that()
			.resideInAPackage(API)
			.should()
			.dependOnClassesThat()
			.resideInAPackage(REPOSITORY)
			.check(classes);
	}

	@Test
	void 컨트롤러는_외부_연동_구현체를_직접_쓰지_않고_서비스를_거친다() {
		noClasses().that().resideInAPackage(API).should().dependOnClassesThat().resideInAPackage(INFRA).check(classes);
	}

	@Test
	void 서비스는_컨트롤러와_외부_연동_구현체를_모른다() {
		noClasses().that()
			.resideInAPackage(APPLICATION)
			.should()
			.dependOnClassesThat()
			.resideInAnyPackage(API, INFRA)
			.check(classes);
	}

	@Test
	void 리포지토리는_리포지토리와_도메인만_안다() {
		noClasses().that()
			.resideInAPackage(REPOSITORY)
			.should()
			.dependOnClassesThat()
			.resideInAnyPackage(API, APPLICATION, INFRA)
			.check(classes);
	}

	@Test
	void 도메인은_다른_계층을_모른다() {
		noClasses().that()
			.resideInAPackage(DOMAIN)
			.should()
			.dependOnClassesThat()
			.resideInAnyPackage(API, APPLICATION, REPOSITORY, INFRA)
			.check(classes);
	}

	@Test
	void 외부_연동_구현체는_컨트롤러를_모른다() {
		noClasses().that().resideInAPackage(INFRA).should().dependOnClassesThat().resideInAPackage(API).check(classes);
	}

	@Test
	void 공통_모듈은_도메인을_모른다() {
		noClasses().that()
			.resideInAPackage("com.mapmeet.api.global..")
			.should()
			.dependOnClassesThat()
			.resideInAPackage("com.mapmeet.api.domain..")
			.check(classes);
	}

}
