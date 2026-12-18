package com.mapmeet.api.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.methods;

import com.mapmeet.api.global.response.ResourceResponse;
import com.mapmeet.api.global.response.ResourcesResponse;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.Test;

import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 성공 응답은 모두 {"content": {"resource": {...}}} 또는 {"content": {"resources": [...]}} 모양이다.
 * 컨트롤러는 ResourceResponse·ResourcesResponse로 감싸서 돌려주고, 본문이 없으면 void로 둔다.
 */
class ResponseEnvelopeRuleTest {

	@Test
	void 컨트롤러는_응답을_content로_감싸서_돌려준다() {
		methods().that()
			.areDeclaredInClassesThat()
			.areAnnotatedWith(RestController.class)
			.and()
			.areMetaAnnotatedWith(RequestMapping.class)
			.should()
			.haveRawReturnType(ResourceResponse.class)
			.orShould()
			.haveRawReturnType(ResourcesResponse.class)
			.orShould()
			.haveRawReturnType(void.class)
			.because("프론트가 모든 성공 응답을 content.resource(s)로 읽는다")
			.check(new ClassFileImporter().withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
				.importPackages("com.mapmeet.api"));
	}

}
