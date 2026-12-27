package com.mapmeet.api.domain.place.repository;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import com.mapmeet.api.domain.place.domain.MapArea;
import com.mapmeet.api.domain.place.domain.Place;
import com.mapmeet.api.domain.place.domain.PlaceKeyword;
import com.mapmeet.api.global.paging.PagedResult;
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

	@Test
	void 검색어의_퍼센트와_밑줄과_역슬래시는_글자_그대로_찾는다() {
		fixtures.place("100% 식당", 37.5665, 126.9780);
		fixtures.place("1000 식당", 37.5665, 126.9780);
		fixtures.place("a_b 상점", 37.5665, 126.9780);
		fixtures.place("acb 상점", 37.5665, 126.9780);
		fixtures.place("c\\d 상점", 37.5665, 126.9780);

		assertThat(search("00%")).containsExactly("100% 식당");
		assertThat(search("a_b")).containsExactly("a_b 상점");
		assertThat(search("c\\d")).containsExactly("c\\d 상점");
	}

	@Test
	void 숨긴_장소는_찾지_않는다() {
		Place hidden = fixtures.place("사라진 카페", 37.5665, 126.9780);
		fixtures.place("남은 카페", 37.5665, 126.9780);
		em.createNativeQuery("update place set active = false where id = :id")
			.setParameter("id", hidden.getId())
			.executeUpdate();

		assertThat(search("카페")).containsExactly("남은 카페");
	}

	@Test
	void 지도_중심에서_가까운_순으로_준다() {
		fixtures.place("먼 카페", 37.5790, 126.9890);
		fixtures.place("가까운 카페", 37.5651, 126.9751);
		fixtures.place("중간 카페", 37.5700, 126.9800);

		assertThat(search("카페")).containsExactly("가까운 카페", "중간 카페", "먼 카페");
	}

	@Test
	void size개씩_나누고_다음_페이지가_있는지_알린다() {
		fixtures.place("첫째 카페", 37.5651, 126.9751);
		fixtures.place("둘째 카페", 37.5700, 126.9800);
		fixtures.place("셋째 카페", 37.5790, 126.9890);

		PagedResult<Place> first = this.placeQueryRepository.search(CITY_HALL, new PlaceKeyword("카페"), 1, 2);
		PagedResult<Place> second = this.placeQueryRepository.search(CITY_HALL, new PlaceKeyword("카페"), 2, 2);

		assertThat(first.items()).extracting(Place::getName).containsExactly("첫째 카페", "둘째 카페");
		assertThat(first.page().hasNext()).isTrue();
		assertThat(second.items()).extracting(Place::getName).containsExactly("셋째 카페");
		assertThat(second.page().hasNext()).isFalse();
	}

	@Test
	void 세계가_다_보이는_영역에서도_찾는다() {
		fixtures.place("서울 카페", 37.5665, 126.9780);

		assertThat(search(new MapArea(-90, -180, 90, 180), "카페")).containsExactly("서울 카페");
	}

	@Test
	void 전국이_보이는_영역에서도_북쪽_경계_밖_장소는_빠진다() {
		fixtures.place("경계 안 카페", 37.4900, 128.0000);
		fixtures.place("경계 밖 카페", 37.5200, 128.0000);

		assertThat(search(new MapArea(33.0, 124.0, 37.5, 132.0), "카페")).containsExactly("경계 안 카페");
	}

	private List<String> search(MapArea area, String keyword) {
		return this.placeQueryRepository.search(area, new PlaceKeyword(keyword), 1, 20)
			.items()
			.stream()
			.map(Place::getName)
			.toList();
	}

	private List<String> search(String keyword) {
		return this.placeQueryRepository.search(CITY_HALL, new PlaceKeyword(keyword), 1, 20)
			.items()
			.stream()
			.map(Place::getName)
			.toList();
	}

}
