package com.mapmeet.api.domain.meeting.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** 장소별 핀은 위도·경도 폭이 각각 0.3도까지인 영역에서만 준다. 더 넓으면 화면이 시군구 묶음을 쓴다 */
class MapAreaTest {

	@Test
	void 위도_경도_폭이_정확히_0_3도면_장소_핀을_줄_수_있다() {
		MapArea area = new MapArea(37.55, 126.85, 37.85, 127.15);

		assertThat(area.fitsPlacePins()).isTrue();
	}

	@Test
	void 위도_폭이_0_3도를_넘으면_장소_핀을_줄_수_없다() {
		MapArea area = new MapArea(37.55, 126.85, 37.8501, 127.15);

		assertThat(area.fitsPlacePins()).isFalse();
	}

	@Test
	void 경도_폭이_0_3도를_넘으면_장소_핀을_줄_수_없다() {
		MapArea area = new MapArea(37.55, 126.85, 37.85, 127.1501);

		assertThat(area.fitsPlacePins()).isFalse();
	}

}
