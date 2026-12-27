package com.mapmeet.api.domain.meeting.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import org.springframework.data.projection.SpelAwareProxyProjectionFactory;

/** 시군구·카테고리별로 센 행을 시군구 하나로 묶는다 */
class DistrictMeetingCountTest {

	@Test
	void 시군구별로_묶고_카테고리별_수를_더해_합계를_낸다() {
		List<DistrictCategoryCountRow> rows = List.of(row("11110", "종로구", "TALK", "대화", 1),
				row("11140", "중구", "FOOD", "맛집", 2), row("11140", "중구", "SPORTS", "운동", 1));

		assertThat(DistrictMeetingCount.group(rows)).containsExactly(
				new DistrictMeetingCount("11110", "서울특별시", "종로구", 1,
						List.of(new CategoryMeetingCount("TALK", "대화", 1))),
				new DistrictMeetingCount("11140", "서울특별시", "중구", 3, List.of(new CategoryMeetingCount("FOOD", "맛집", 2),
						new CategoryMeetingCount("SPORTS", "운동", 1))));
	}

	/** 조회 결과와 같은 모양의 행. 스프링을 띄우지 않고 인터페이스만 채운다 */
	private static DistrictCategoryCountRow row(String districtCode, String districtName, String categoryCode,
			String categoryName, long meetingCount) {
		return new SpelAwareProxyProjectionFactory().createProjection(DistrictCategoryCountRow.class,
				Map.of("districtCode", districtCode, "provinceName", "서울특별시", "districtName", districtName,
						"categoryCode", categoryCode, "categoryName", categoryName, "meetingCount", meetingCount));
	}

}
