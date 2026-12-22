package com.mapmeet.api.architecture;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;

/** 구조 검사가 같이 쓰는 운영 코드 클래스 목록. 읽는 데 오래 걸려 JVM당 한 번만 읽는다 */
final class ProductionClasses {

	static final JavaClasses ALL = new ClassFileImporter()
		.withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
		.importPackages("com.mapmeet.api");

	private ProductionClasses() {
	}

}
