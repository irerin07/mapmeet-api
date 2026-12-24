package com.mapmeet.api.domain.place.domain;

import java.util.List;

import com.mapmeet.api.support.RepositoryTestSupport;
import com.querydsl.jpa.impl.JPAQueryFactory;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 영역 조건이 SPATIAL 인덱스를 타는지. Hibernate가 조건을 {@code MBRContains(...) = 1}로 내보내면 결과는 같지만 인덱스를
 * 못 타고 모든 장소를 훑는다. 결과만 보는 테스트로는 알 수 없어 이 연결이 읽은 행 수를 센다. 다른 표와 이으면 MySQL이 표 통계에 따라 읽는 순서를
 * 바꿔 행 수가 흔들리므로 장소 표만 읽는다.
 */
class PlaceWithinIndexTest extends RepositoryTestSupport {

	private static final int FAR_PLACES = 3000;

	private static final MapArea CITY_HALL = new MapArea(37.55, 126.96, 37.58, 126.99);

	@Autowired
	JPAQueryFactory queryFactory;

	@Test
	void 영역_조건은_영역_밖_장소를_훑지_않는다() {
		Place near = fixtures.place(37.5665, 126.9780);
		insertFarPlaces();
		long readBefore = rowsRead();

		List<Long> found = this.queryFactory.select(QPlace.place.id)
			.from(QPlace.place)
			.where(PlaceExpressions.within(QPlace.place, CITY_HALL))
			.fetch();

		assertThat(found).containsExactly(near.getId());
		assertThat(rowsRead() - readBefore).isLessThan(FAR_PLACES / 10);
	}

	/** 부산 근처에 장소를 많이 만든다 */
	private void insertFarPlaces() {
		em.createNativeQuery("set session cte_max_recursion_depth = " + FAR_PLACES).executeUpdate();
		em.createNativeQuery("""
				insert into place (source, source_id, name, location, data_version)
				with recursive seq as (select 1 as n union all select n + 1 from seq where n < :count)
				select 'SANGGA', concat('FAR-', n), concat('먼 장소 ', n),
				       ST_SRID(POINT(129 + n / 10000, 35 + n / 10000), 4326), 'FAR'
				from seq
				""").setParameter("count", FAR_PLACES).executeUpdate();
	}

	/** 이 연결이 지금까지 읽은 행 수 (MySQL의 Handler_read_% 합계) */
	private long rowsRead() {
		return em.createNativeQuery("show session status like 'Handler_read%'", Object[].class)
			.getResultList()
			.stream()
			.mapToLong((row) -> Long.parseLong(((Object[]) row)[1].toString()))
			.sum();
	}

}
