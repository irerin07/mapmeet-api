package com.mapmeet.api.domain.place.repository;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import com.mapmeet.api.domain.place.domain.MapArea;
import com.mapmeet.api.domain.place.domain.Place;
import com.mapmeet.api.domain.place.domain.PlaceKeyword;
import com.mapmeet.api.support.RepositoryTestSupport;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;

/** 장소 검색: 지도 영역 안에서 이름에 검색어가 들어간 장소 */
@Import(PlaceQueryRepository.class)
class PlaceSearchQueryTest extends RepositoryTestSupport {

	/** 서울시청 주변. 중심은 37.565, 126.975 */
	private static final MapArea CITY_HALL = new MapArea(37.55, 126.96, 37.58, 126.99);

	@Autowired
	PlaceQueryRepository placeQueryRepository;

	@Test
	void 영역_안에서_이름에_검색어가_들어간_장소만_찾는다() {
		fixtures.place("행복한카페 시청점", 37.5665, 126.9780);
		fixtures.place("행복한김밥", 37.5665, 126.9780);
		fixtures.place("북쪽 카페", 37.5801, 126.9780);
		fixtures.place("동쪽 카페", 37.5665, 126.9901);

		assertThat(search("카페")).containsExactly("행복한카페 시청점");
	}

	@Test
	void 영어는_대소문자를_가리지_않고_기호가_든_이름도_찾는다() {
		fixtures.place("TAXI 라운지", 37.5665, 126.9780);
		fixtures.place("KT&G 상상마당", 37.5665, 126.9780);

		assertThat(search("taxi")).containsExactly("TAXI 라운지");
		assertThat(search("KT&G")).containsExactly("KT&G 상상마당");
	}

	@Test
	void 여러_단어면_순서와_상관없이_모두_들어간_이름만_찾는다() {
		fixtures.place("스타벅스 강남점", 37.5665, 126.9780);
		fixtures.place("스타벅스 시청점", 37.5665, 126.9780);
		fixtures.place("강남 김밥", 37.5665, 126.9780);

		assertThat(search("강남 스타벅스")).containsExactly("스타벅스 강남점");
	}

	private List<String> search(String keyword) {
		return this.placeQueryRepository.search(CITY_HALL, new PlaceKeyword(keyword), 1, 20)
			.items()
			.stream()
			.map(Place::getName)
			.toList();
	}

}
