package com.mapmeet.api.domain.meeting.application;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

import com.mapmeet.api.domain.meeting.domain.MeetingFilter;
import com.mapmeet.api.domain.meeting.domain.PlacePinRow;
import com.mapmeet.api.domain.meeting.domain.ProvincePinRow;
import com.mapmeet.api.domain.meeting.domain.RegionPinRow;
import com.mapmeet.api.domain.meeting.repository.MeetingRepository;
import com.mapmeet.api.domain.place.application.PlaceReader;
import com.mapmeet.api.domain.place.domain.MapArea;
import com.mapmeet.api.domain.place.domain.Place;
import com.mapmeet.api.global.error.ApiException;
import com.mapmeet.api.global.error.ErrorCode;
import com.mapmeet.api.global.paging.PagedResult;
import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 지도에서 모임 찾기 */
@Service
@RequiredArgsConstructor
public class MeetingMapService {

	private final MeetingRepository meetingRepository;

	private final PlaceReader placeReader;

	private final Clock clock;

	/** 영역 안 장소마다 보이는 모임 수. 장소 핀을 주기에 너무 넓은 영역이면 400 {@code MAP_AREA_TOO_LARGE} */
	@Transactional(readOnly = true)
	public List<PlacePinRow> findPlacePins(MapArea area, MeetingFilter filter) {
		if (!area.fitsPlacePins()) {
			throw new ApiException(ErrorCode.MAP_AREA_TOO_LARGE);
		}

		return this.meetingRepository.findPlacePins(area, LocalDateTime.now(this.clock), filter);
	}

	/** 축소한 지도의 시군구 묶음. 전국 시군구를 모두 준다 */
	@Transactional(readOnly = true)
	public List<RegionPinRow> findRegionPins(MeetingFilter filter) {
		return this.meetingRepository.findRegionPins(LocalDateTime.now(this.clock), filter);
	}

	/** 넓게 축소한 지도의 시도 묶음. 전국 시도를 모두 준다 */
	@Transactional(readOnly = true)
	public List<ProvincePinRow> findProvincePins(MeetingFilter filter) {
		return this.meetingRepository.findProvincePins(LocalDateTime.now(this.clock), filter);
	}

	/** 핀을 눌렀을 때 그 장소의 보이는 모임. 없거나 숨긴 장소면 404 {@code PLACE_NOT_FOUND} */
	@Transactional(readOnly = true)
	public PagedResult<PlaceMeeting> findPlaceMeetings(long placeId, MeetingFilter filter, int page, int size) {
		Place place = this.placeReader.getActive(placeId);
		LocalDateTime now = LocalDateTime.now(this.clock);

		return this.meetingRepository.findPlaceMeetings(place.getId(), now, filter, page, size)
			.map((row) -> PlaceMeeting.of(row, now));
	}

}
