package com.mapmeet.api.support;

import com.mapmeet.api.global.config.QuerydslConfig;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

/**
 * 엔티티·리포지토리·Querydsl 쿼리 테스트의 부모 클래스. JPA 계층만 띄우고 실제 MySQL을 쓴다. 테스트마다 트랜잭션이 걸리고 끝나면 롤백된다.
 * Querydsl 리포지토리(@Repository 클래스)는 하위 클래스에서 @Import 한다.
 */
@DataJpaTest
@ActiveProfiles("local")
@Import({ TestHarnessConfiguration.class, QuerydslConfig.class })
public abstract class RepositoryTestSupport {

	@Autowired
	protected EntityManager em;

	@Autowired
	protected TestFixtures fixtures;

	@Autowired
	protected TestClock clock;

	@BeforeEach
	void resetHarnessClock() {
		this.clock.reset();
	}

	/** 쓰기 지연된 SQL을 보내고 1차 캐시를 비워, 다음 조회가 DB 값을 읽게 한다 */
	protected void flushAndClear() {
		this.em.flush();
		this.em.clear();
	}

}
