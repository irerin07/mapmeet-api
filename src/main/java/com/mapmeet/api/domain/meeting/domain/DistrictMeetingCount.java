package com.mapmeet.api.domain.meeting.domain;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** 시군구 하나의 모임 수와 카테고리별 내역. 모임이 있는 카테고리만 담는다 */
public record DistrictMeetingCount(String districtCode, String provinceName, String name, long meetingCount,
		List<CategoryMeetingCount> categories) {

	/** 시군구·카테고리별로 센 행을 시군구별로 묶는다. 받은 순서를 지킨다 */
	public static List<DistrictMeetingCount> group(List<DistrictCategoryCountRow> rows) {
		Map<String, List<DistrictCategoryCountRow>> rowsByDistrict = rows.stream()
			.collect(Collectors.groupingBy(DistrictCategoryCountRow::getDistrictCode, LinkedHashMap::new,
					Collectors.toList()));

		return rowsByDistrict.values().stream().map(DistrictMeetingCount::ofDistrict).toList();
	}

	private static DistrictMeetingCount ofDistrict(List<DistrictCategoryCountRow> rows) {
		DistrictCategoryCountRow district = rows.getFirst();
		long total = rows.stream().mapToLong(DistrictCategoryCountRow::getMeetingCount).sum();
		List<CategoryMeetingCount> categories = rows.stream()
			.map((row) -> new CategoryMeetingCount(row.getCategoryCode(), row.getCategoryName(), row.getMeetingCount()))
			.toList();

		return new DistrictMeetingCount(district.getDistrictCode(), district.getProvinceName(),
				district.getDistrictName(), total, categories);
	}

}
