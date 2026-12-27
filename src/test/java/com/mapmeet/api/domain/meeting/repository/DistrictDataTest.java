package com.mapmeet.api.domain.meeting.repository;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import com.mapmeet.api.support.RepositoryTestSupport;
import org.junit.jupiter.api.Test;

/**
 * 시군구 표에 들어간 데이터 검사. 출처는 법정동코드 전체자료(2026-11-25)의 현존 시군구이고, 지도 묶음은 가장 작은 시군구 단위라 구가 있는
 * 시(수원시 등)는 시 행 없이 구만 둔다.
 */
class DistrictDataTest extends RepositoryTestSupport {

	@Test
	void 구가_있는_시를_뺀_현존_시군구_256개가_들어_있다() {
		Number count = (Number) em.createNativeQuery("select count(*) from district").getSingleResult();

		assertThat(count.longValue()).isEqualTo(256L);
	}

	@Test
	void 구가_있는_시는_시_행_없이_구만_있다() {
		@SuppressWarnings("unchecked")
		List<Object> parents = em.createNativeQuery("""
				select c.code from district c
				where exists (select 1 from district g
				              where g.province_name = c.province_name and g.name like concat(c.name, ' %'))
				""").getResultList();

		assertThat(parents).isEmpty();
	}

	@Test
	void 대표_시군구의_코드와_이름이_맞다() {
		@SuppressWarnings("unchecked")
		List<Object[]> rows = em.createNativeQuery("""
				select code, province_name, name from district
				where code in ('11110', '36110', '12330', '41111', '51110', '52113', '50130', '41110')
				order by code
				""").getResultList();

		assertThat(rows).extracting((r) -> r[0] + " " + r[1] + " " + r[2])
			.containsExactly("11110 서울특별시 종로구", "12330 전남광주통합특별시 광산구", "36110 세종특별자치시 세종특별자치시", "41111 경기도 수원시 장안구",
					"50130 제주특별자치도 서귀포시", "51110 강원특별자치도 춘천시", "52113 전북특별자치도 전주시 덕진구");
	}

	@Test
	void 대표_위치가_없는_시군구는_공식_경계_자료가_아직_없는_새_구_6개뿐이다() {
		@SuppressWarnings("unchecked")
		List<Object> codes = em
			.createNativeQuery("select code from district where latitude is null or longitude is null order by code")
			.getResultList();

		assertThat(codes).containsExactly("28275", "28290", "41591", "41593", "41595", "41597");
	}

	@Test
	void 대표_위치는_모두_한국_안이다() {
		Number outside = (Number) em.createNativeQuery("""
				select count(*) from district
				where latitude not between 33 and 39 or longitude not between 124 and 132
				""").getSingleResult();

		assertThat(outside.longValue()).isZero();
	}

	@Test
	void 대표_위치는_경계_자료에서_계산한_값이다() {
		@SuppressWarnings("unchecked")
		List<Object[]> rows = em.createNativeQuery("""
				select code, latitude, longitude from district
				where code in ('11110', '28155', '50130') order by code
				""").getResultList();

		assertThat(rows).extracting((r) -> r[0] + " " + r[1] + " " + r[2])
			.containsExactly("11110 37.5949098 126.9773538", "28155 37.4709542 126.484687",
					"50130 33.3249869 126.5816004");
	}

}
