package com.mapmeet.api.domain.meeting.repository;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import com.mapmeet.api.support.RepositoryTestSupport;
import org.junit.jupiter.api.Test;

/** 시도 표에 들어간 데이터 검사. 시군구와는 코드 앞 2자리로 이어진다 */
class ProvinceDataTest extends RepositoryTestSupport {

	@Test
	void 시도_16개가_있고_모든_시군구가_이름이_같은_시도에_이어진다() {
		Number provinces = (Number) em.createNativeQuery("select count(*) from province").getSingleResult();
		@SuppressWarnings("unchecked")
		List<Object> unmatched = em.createNativeQuery("""
				select d.code from district d
				left join province p on p.code = left(d.code, 2) and p.name = d.province_name
				where p.code is null
				""").getResultList();

		assertThat(provinces.longValue()).isEqualTo(16L);
		assertThat(unmatched).isEmpty();
	}

	@Test
	void 대표_위치는_그_시도_안_시군구의_대표_위치_중_하나다() {
		@SuppressWarnings("unchecked")
		List<Object> outside = em.createNativeQuery("""
				select p.name from province p
				where not exists (select 1 from district d
				                  where left(d.code, 2) = p.code
				                    and d.latitude = p.latitude and d.longitude = p.longitude)
				""").getResultList();

		assertThat(outside).isEmpty();
	}

}
