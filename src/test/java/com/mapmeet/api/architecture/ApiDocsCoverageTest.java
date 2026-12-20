package com.mapmeet.api.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;

/**
 * 프런트엔드용 API 문서(docs/api.md)가 컨트롤러와 어긋나지 않게 한다. API마다 문서에 "### `POST /api/...`" 제목이 하나씩
 * 있어야 하고, 문서의 제목은 모두 실제 API여야 한다. 설명·필드가 맞는지는 검사하지 못하니 API를 바꾸는 PR에서 함께 고친다.
 */
class ApiDocsCoverageTest {

	private static final Path API_DOCS = Path.of("docs/api.md");

	private static final Pattern DOC_HEADING = Pattern.compile("^### `([A-Z]+ /\\S+)`", Pattern.MULTILINE);

	@Test
	void 모든_API가_API_문서에_있다() throws IOException {
		Set<String> documented = documentedEndpoints();

		assertThat(controllerEndpoints()).as("docs/api.md에 '### `메서드 경로`' 제목이 없는 API").allMatch(documented::contains);
	}

	@Test
	void API_문서의_API는_모두_실제로_있다() throws IOException {
		Set<String> endpoints = controllerEndpoints();

		assertThat(documentedEndpoints()).as("docs/api.md에는 있지만 컨트롤러에 없는 API").allMatch(endpoints::contains);
	}

	private static Set<String> documentedEndpoints() throws IOException {
		Matcher matcher = DOC_HEADING.matcher(Files.readString(API_DOCS));
		Set<String> documented = new TreeSet<>();
		while (matcher.find()) {
			documented.add(matcher.group(1));
		}

		return documented;
	}

	private static Set<String> controllerEndpoints() {
		Set<String> endpoints = new TreeSet<>();
		for (JavaClass controller : new ClassFileImporter()
			.withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
			.importPackages("com.mapmeet.api")) {
			if (controller.isAnnotatedWith(RestController.class)) {
				endpoints.addAll(endpointsOf(controller.reflect()));
			}
		}

		return endpoints;
	}

	private static List<String> endpointsOf(Class<?> controller) {
		RequestMapping base = AnnotatedElementUtils.findMergedAnnotation(controller, RequestMapping.class);
		String[] prefixes = (base == null || base.path().length == 0) ? new String[] { "" } : base.path();
		List<String> endpoints = new ArrayList<>();
		for (Method method : controller.getDeclaredMethods()) {
			RequestMapping mapping = AnnotatedElementUtils.findMergedAnnotation(method, RequestMapping.class);
			if (mapping == null) {
				continue;
			}

			String[] paths = (mapping.path().length == 0) ? new String[] { "" } : mapping.path();
			for (RequestMethod httpMethod : mapping.method()) {
				for (String prefix : prefixes) {
					for (String path : paths) {
						endpoints.add(httpMethod.name() + " " + prefix + path);
					}
				}
			}
		}

		return endpoints;
	}

}
