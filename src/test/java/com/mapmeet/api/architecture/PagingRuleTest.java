package com.mapmeet.api.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.Test;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;

/**
 * 목록 API는 Spring Data의 Pageable을 받지 않고 page·size를 int로 받는다 (Paging 참고). 서비스·리포지토리도 int
 * 그대로 넘기므로 Spring Data의 페이징 타입을 어디서도 쓰지 않는다.
 */
class PagingRuleTest {

	@Test
	void 스프링_데이터_페이징_타입을_쓰지_않고_page와_size를_int로_받는다() {
		noClasses().that()
			.resideInAPackage("com.mapmeet.api..")
			.should()
			.dependOnClassesThat()
			.belongToAnyOf(Pageable.class, PageRequest.class, Page.class, Slice.class)
			.because("페이징은 page·size를 int로 받아 Paging.offset()으로 처리한다")
			.check(new ClassFileImporter().withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
				.importPackages("com.mapmeet.api"));
	}

}
