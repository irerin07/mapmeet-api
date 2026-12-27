package com.mapmeet.api.domain.place.repository;

import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import com.mapmeet.api.domain.place.domain.MapArea;
import com.mapmeet.api.domain.place.domain.Place;
import com.mapmeet.api.domain.place.domain.PlaceKeyword;
import com.mapmeet.api.global.paging.PagedResult;
import com.mapmeet.api.global.paging.Paging;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.hibernate.Session;
import org.hibernate.query.NativeQuery;

import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class PlaceQueryRepository {

	private final EntityManager em;

	/**
	 * 지도 영역 안에서 이름에 검색어가 들어간 장소. SPATIAL 인덱스로 영역을 좁힌 뒤 이름을 LIKE로 비교한다. FULLTEXT(ngram)는
	 * 'KT&amp;G'처럼 기호가 든 이름과 'TAXI'처럼 불용어로만 쪼개지는 이름을 찾지 못해 쓰지 않는다.
	 *
	 * <p>
	 * 다각형의 위아래 변은 지구 곡면을 따라 휘어서 영역이 넓으면 경계 밖 장소도 걸린다. 그래서 다각형은 인덱스로 후보를 줄이는 데만 쓰고, 영역
	 * 안인지는 위도·경도로 정한다
	 */
	public PagedResult<Place> search(MapArea area, PlaceKeyword keyword, int page, int size) {
		List<String> words = keyword.words();
		boolean usePolygon = area.fitsPolygon();
		NativeQuery<Place> query = this.em.unwrap(Session.class)
			.createNativeQuery("""
					select p.* from place p
					where %s
					  and ST_Latitude(p.location) between :swLat and :neLat
					  and ST_Longitude(p.location) between :swLng and :neLng
					  and p.active
					  and %s
					order by ST_Distance_Sphere(p.location, ST_GeomFromText(:center, 4326)), p.id
					limit :limit offset :offset
					""".formatted(usePolygon ? "MBRContains(ST_GeomFromText(:area, 4326), p.location)" : "true",
					nameContainsAll(words.size())), Place.class);

		if (usePolygon) {
			query.setParameter("area", area.toPolygonWkt());
		}

		query.setParameter("swLat", area.swLat());
		query.setParameter("swLng", area.swLng());
		query.setParameter("neLat", area.neLat());
		query.setParameter("neLng", area.neLng());
		query.setParameter("center", area.toCenterWkt());
		query.setParameter("limit", Paging.fetchSize(size));
		query.setParameter("offset", Paging.offset(page, size));
		for (int i = 0; i < words.size(); i++) {
			query.setParameter("word" + i, "%" + escapeLike(words.get(i)) + "%");
		}

		return PagedResult.fromFetched(query.getResultList(), page, size);
	}

	/** 단어 수만큼 조건을 만든다. 단어는 SQL에 붙이지 않고 파라미터(:word0, :word1 ...)로 넘긴다 */
	private static String nameContainsAll(int wordCount) {
		return IntStream.range(0, wordCount)
			.mapToObj((i) -> "p.name like :word" + i)
			.collect(Collectors.joining(" and "));
	}

	/** LIKE에서 특별한 뜻이 있는 글자(\, %, _)를 글자 그대로 비교하게 한다. MySQL LIKE의 기본 이스케이프 문자는 역슬래시다 */
	private static String escapeLike(String word) {
		return word.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
	}

}
