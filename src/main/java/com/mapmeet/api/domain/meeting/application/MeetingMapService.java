package com.mapmeet.api.domain.meeting.application;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

import com.mapmeet.api.domain.meeting.domain.MapArea;
import com.mapmeet.api.domain.meeting.domain.PlacePinRow;
import com.mapmeet.api.domain.meeting.repository.MeetingRepository;
import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 지도에서 모임 찾기 */
@Service
@RequiredArgsConstructor
public class MeetingMapService {

	private final MeetingRepository meetingRepository;

	private final Clock clock;

	/** 영역 안 장소마다 보이는 모임 수 */
	@Transactional(readOnly = true)
	public List<PlacePinRow> findPlacePins(MapArea area, boolean applicableOnly) {
		return this.meetingRepository.findPlacePins(area, LocalDateTime.now(this.clock), applicableOnly);
	}

}
