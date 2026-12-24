package com.mapmeet.api.domain.meeting.repository;

import java.time.LocalDateTime;
import java.util.List;

import com.mapmeet.api.domain.meeting.domain.DistrictCategoryCountRow;
import com.mapmeet.api.domain.meeting.domain.MeetingFilter;
import com.mapmeet.api.domain.meeting.domain.MeetingListRow;
import com.mapmeet.api.domain.meeting.domain.PlaceMeetingRow;
import com.mapmeet.api.domain.meeting.domain.PlacePinRow;
import com.mapmeet.api.domain.meeting.domain.ProvincePinRow;
import com.mapmeet.api.domain.meeting.domain.RegionPinRow;
import com.mapmeet.api.domain.place.domain.MapArea;
import com.mapmeet.api.global.paging.PagedResult;

/** 지도와 목록에서 모임을 찾는 Querydsl 쿼리. 보이는 모임의 조건은 모두 {@link MeetingConditions}를 쓴다 */
public interface MeetingMapRepository {

	/** 지도 핀: 영역 안 장소마다 보이는 모임 수 */
	List<PlacePinRow> findPlacePins(MapArea area, LocalDateTime now, MeetingFilter filter);

	default List<PlacePinRow> findPlacePins(MapArea area, LocalDateTime now, boolean applicableOnly) {
		return findPlacePins(area, now, MeetingFilter.viewing(applicableOnly));
	}

	/**
	 * 축소한 지도의 시군구 묶음: 시군구마다 보이는 모임 수와 고정된 대표 위치. 대표 위치가 없는 시군구(경계 자료가 아직 없는 새 구)는 보이는 모임이
	 * 있는 장소들의 평균 위치. 전국 시군구가 256개라 영역으로 자르지 않고 모두 준다. 시군구 코드가 없거나 시군구 표에 없는(폐지된 옛 코드) 장소는
	 * 빠진다
	 */
	List<RegionPinRow> findRegionPins(LocalDateTime now, MeetingFilter filter);

	default List<RegionPinRow> findRegionPins(LocalDateTime now, boolean applicableOnly) {
		return findRegionPins(now, MeetingFilter.viewing(applicableOnly));
	}

	/**
	 * 넓게 축소한 지도의 시도 묶음: 시도마다 보이는 모임 수와 고정된 대표 위치. 시군구 표를 거쳐 이어서, 시군구 묶음에서 빠지는 장소(코드가 없거나
	 * 폐지된 옛 코드)는 여기서도 빠지고 두 묶음의 합계가 같다
	 */
	List<ProvincePinRow> findProvincePins(LocalDateTime now, MeetingFilter filter);

	default List<ProvincePinRow> findProvincePins(LocalDateTime now, boolean applicableOnly) {
		return findProvincePins(now, MeetingFilter.viewing(applicableOnly));
	}

	/**
	 * 비회원에게 보여 줄 시군구·카테고리별 보이는 모임 수. 시군구 코드 순, 그 안에서 카테고리 정렬 순서. 시군구 묶음에서 빠지는 장소(코드가 없거나
	 * 폐지된 옛 코드)는 여기서도 빠진다. 비회원에게 장소가 드러나지 않게 위치는 읽지 않는다
	 */
	List<DistrictCategoryCountRow> countByDistrictAndCategory(LocalDateTime now, boolean applicableOnly);

	/** 핀을 눌렀을 때 그 장소의 보이는 모임. 집합 시각 순, count 없이 다음 페이지 여부만 안다 */
	PagedResult<PlaceMeetingRow> findPlaceMeetings(long placeId, LocalDateTime now, MeetingFilter filter, int page,
			int size);

	default PagedResult<PlaceMeetingRow> findPlaceMeetings(long placeId, LocalDateTime now, boolean applicableOnly,
			int page, int size) {
		return findPlaceMeetings(placeId, now, MeetingFilter.viewing(applicableOnly), page, size);
	}

	/**
	 * 지도 대신 보는 전체 목록: 전국의 보이는 모임을 집합 시각이 가까운 순으로, count 없이 다음 페이지 여부만 안다. 시군구·시도 묶음과 달리
	 * 시군구를 모르는 장소의 모임도 지역 이름 없이 나온다
	 */
	PagedResult<MeetingListRow> findMeetings(LocalDateTime now, MeetingFilter filter, int page, int size);

}
