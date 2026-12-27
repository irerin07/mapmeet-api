package com.mapmeet.api.domain.meeting.domain;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** {@link DistrictCategoryCountRow}를 채우는 조회 결과 */
@Getter
@RequiredArgsConstructor
public class DistrictCategoryCount implements DistrictCategoryCountRow {

	private final String districtCode;

	private final String provinceName;

	private final String districtName;

	private final String categoryCode;

	private final String categoryName;

	private final Long meetingCount;

}
