package com.mapmeet.api.global.response;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** page는 1부터 센다 */
class PageInfoTest {

	@Test
	void 중간_페이지는_앞뒤_페이지가_있다() {
		PageInfo info = PageInfo.of(2, 20, 20, 734);

		assertThat(info).isEqualTo(new PageInfo(2, 20, 20, 734, 37, true, true));
	}

	@Test
	void 마지막_페이지는_다음_페이지가_없고_남은_개수만_담긴다() {
		PageInfo info = PageInfo.of(37, 20, 14, 734);

		assertThat(info.hasNext()).isFalse();
		assertThat(info.hasPrevious()).isTrue();
		assertThat(info.numberOfElements()).isEqualTo(14);
	}

	@Test
	void 전체_개수가_size로_나눠떨어지면_페이지를_더_만들지_않는다() {
		assertThat(PageInfo.of(1, 20, 20, 40).totalPages()).isEqualTo(2);
		assertThat(PageInfo.of(2, 20, 20, 40).hasNext()).isFalse();
	}

	@Test
	void 결과가_없으면_전체_페이지는_0이고_앞뒤_페이지도_없다() {
		assertThat(PageInfo.of(1, 20, 0, 0)).isEqualTo(new PageInfo(1, 20, 0, 0, 0, false, false));
	}

}
