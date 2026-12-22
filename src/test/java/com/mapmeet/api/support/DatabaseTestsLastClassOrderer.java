package com.mapmeet.api.support;

import java.util.Comparator;

import org.junit.jupiter.api.ClassDescriptor;
import org.junit.jupiter.api.ClassOrderer;
import org.junit.jupiter.api.ClassOrdererContext;

/**
 * DB가 필요 없는 테스트를 먼저 돌리고, 그동안 MySQL 컨테이너를 뒤에서 띄운다. 컨테이너가 뜨는 약 6초를 기다리기만 하지 않으려는 것이다. DB
 * 테스트가 하나도 없는 실행(단위 테스트만 고른 경우)에서는 컨테이너를 띄우지 않는다. junit-platform.properties가 이 클래스를 등록한다.
 */
public class DatabaseTestsLastClassOrderer implements ClassOrderer {

	@Override
	public void orderClasses(ClassOrdererContext context) {
		if (context.getClassDescriptors().stream().anyMatch(DatabaseTestsLastClassOrderer::usesDatabase)) {
			TestcontainersConfiguration.startInBackground();
		}

		context.getClassDescriptors().sort(Comparator.comparing(DatabaseTestsLastClassOrderer::usesDatabase));
	}

	private static boolean usesDatabase(ClassDescriptor descriptor) {
		return IntegrationTestSupport.class.isAssignableFrom(descriptor.getTestClass())
				|| RepositoryTestSupport.class.isAssignableFrom(descriptor.getTestClass());
	}

}
