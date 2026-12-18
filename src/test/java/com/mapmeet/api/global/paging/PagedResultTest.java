package com.mapmeet.api.global.paging;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

/**
 * 기본 페이징은 size + 1개를 가져와 다음 페이지가 있는지만 안다 (count 쿼리 없음). 전체 개수가 필요한 화면만 withTotal을 쓴다.
 */
class PagedResultTest {

	@Test
	void size보다_하나_더_가져왔으면_다음_페이지가_있고_남는_하나는_버린다() {
		PagedResult<Integer> result = PagedResult.fromFetched(List.of(1, 2, 3), 1, 2);

		assertThat(result.items()).containsExactly(1, 2);
		assertThat(result.page()).isEqualTo(new PageInfo(1, 2, true, null));
	}

	@Test
	void size만큼_이하로_가져왔으면_다음_페이지가_없다() {
		assertThat(PagedResult.fromFetched(List.of(1, 2), 3, 2).page()).isEqualTo(new PageInfo(3, 2, false, null));
		assertThat(PagedResult.fromFetched(List.of(), 1, 20).page().hasNext()).isFalse();
	}

	@Test
	void 가져올_개수는_size보다_하나_많다() {
		assertThat(Paging.fetchSize(20)).isEqualTo(21);
	}

	@Test
	void 전체_개수를_알면_전체_개수와_다음_페이지_여부를_담는다() {
		// 전체 45개, 20개씩: 1~20 / 21~40 / 41~45
		assertThat(PagedResult.withTotal(List.of(21), 2, 20, 45).page()).isEqualTo(new PageInfo(2, 20, true, 45L));
		assertThat(PagedResult.withTotal(List.of(41), 3, 20, 45).page().hasNext()).isFalse();
		assertThat(PagedResult.withTotal(List.of(21), 2, 20, 40).page().hasNext()).isFalse();
	}

	@Test
	void 항목을_바꿔도_페이지_정보는_그대로다() {
		PagedResult<String> mapped = PagedResult.fromFetched(List.of(1, 2, 3), 1, 2).map(String::valueOf);

		assertThat(mapped.items()).containsExactly("1", "2");
		assertThat(mapped.page()).isEqualTo(new PageInfo(1, 2, true, null));
	}

}
