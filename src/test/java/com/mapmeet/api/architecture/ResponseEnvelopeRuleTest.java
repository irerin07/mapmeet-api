package com.mapmeet.api.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.methods;

import com.mapmeet.api.global.response.ApiResponse;
import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaMethod;
import com.tngtech.archunit.core.domain.JavaParameterizedType;
import com.tngtech.archunit.core.domain.JavaType;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.conditions.ArchConditions;
import org.junit.jupiter.api.Test;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 성공 응답 본문은 모두 {"data": ...} 모양이다. 컨트롤러는 ApiResponse로 감싸서 돌려준다. 헤더·상태가 필요하면
 * ResponseEntity&lt;ApiResponse&lt;…&gt;&gt;, 본문이 없으면 void나 ResponseEntity&lt;Void&gt;를
 * 쓴다.
 */
class ResponseEnvelopeRuleTest {

	@Test
	void 컨트롤러는_응답_본문을_data로_감싸서_돌려준다() {
		methods().that()
			.areDeclaredInClassesThat()
			.areAnnotatedWith(RestController.class)
			.and()
			.areMetaAnnotatedWith(RequestMapping.class)
			.should(returnWrappedBody())
			.because("프론트가 모든 성공 응답을 data로 읽는다")
			.check(new ClassFileImporter().withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
				.importPackages("com.mapmeet.api"));
	}

	private static ArchCondition<JavaMethod> returnWrappedBody() {
		return ArchConditions.be(DescribedPredicate.describe(
				"return ApiResponse, ResponseEntity<ApiResponse>, ResponseEntity<Void> or void",
				(method) -> isWrapped(method.getReturnType())));
	}

	private static boolean isWrapped(JavaType type) {
		String raw = type.toErasure().getName();
		if (raw.equals(ApiResponse.class.getName()) || raw.equals("void")) {
			return true;
		}

		if (!raw.equals(ResponseEntity.class.getName()) || !(type instanceof JavaParameterizedType parameterized)) {
			return false;
		}

		String body = parameterized.getActualTypeArguments().get(0).toErasure().getName();
		return body.equals(ApiResponse.class.getName()) || body.equals(Void.class.getName());
	}

}
