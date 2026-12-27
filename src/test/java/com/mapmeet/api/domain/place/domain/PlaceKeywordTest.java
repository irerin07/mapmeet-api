package com.mapmeet.api.domain.place.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** 검색어를 공백으로 나눈 단어. 장소 이름에 모두 들어 있어야 찾는다 */
class PlaceKeywordTest {

	@Test
	void 한_단어면_그대로_한_개다() {
		assertThat(new PlaceKeyword("스타벅스").words()).containsExactly("스타벅스");
	}

	@Test
	void 공백이_여러_칸이거나_전각_공백이어도_단어로_나눈다() {
		assertThat(new PlaceKeyword("스타벅스  강남\u3000역").words()).containsExactly("스타벅스", "강남", "역");
	}

}
