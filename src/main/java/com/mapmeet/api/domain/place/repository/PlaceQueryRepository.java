package com.mapmeet.api.domain.place.repository;

import java.util.List;

import com.mapmeet.api.domain.place.domain.MapArea;
import com.mapmeet.api.domain.place.domain.Place;
import com.mapmeet.api.domain.place.domain.PlaceKeyword;
import com.mapmeet.api.global.paging.PagedResult;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class PlaceQueryRepository {

	private final EntityManager em;

	/**
	 * 지도 영역 안에서 이름에 검색어가 들어간 장소. SPATIAL 인덱스로 영역을 좁힌 뒤 이름을 LIKE로 비교한다. FULLTEXT(ngram)는
	 * 'KT&amp;G'처럼 기호가 든 이름과 'TAXI'처럼 불용어로만 쪼개지는 이름을 찾지 못해 쓰지 않는다
	 */
	public PagedResult<Place> search(MapArea area, PlaceKeyword keyword, int page, int size) {
		List<Place> places = this.em.createNativeQuery("""
				select p.* from place p
				where MBRContains(ST_GeomFromText(:area, 4326), p.location)
				  and p.name like concat('%', :keyword, '%')
				""", Place.class)
			.setParameter("area", area.toPolygonWkt())
			.setParameter("keyword", keyword.value())
			.getResultList();

		return PagedResult.fromFetched(places, page, size);
	}

}
