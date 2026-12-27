package com.mapmeet.api.domain.meeting.application;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

import com.mapmeet.api.domain.meeting.domain.DistrictMeetingCount;
import com.mapmeet.api.domain.meeting.repository.MeetingRepository;
import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 비회원에게 보여 줄 모임 수 */
@Service
@RequiredArgsConstructor
public class MeetingCountService {

	private final MeetingRepository meetingRepository;

	private final Clock clock;

	/** 시군구마다 신청 가능한 모임 수. 가입한 뒤 지도의 기본 보기('신청 가능만')와 숫자가 맞도록 다른 보기는 두지 않는다 */
	@Transactional(readOnly = true)
	public List<DistrictMeetingCount> countApplicableByDistrict() {
		return DistrictMeetingCount
			.group(this.meetingRepository.countByDistrictAndCategory(LocalDateTime.now(this.clock), true));
	}

}
