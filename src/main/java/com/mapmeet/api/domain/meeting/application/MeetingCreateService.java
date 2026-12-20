package com.mapmeet.api.domain.meeting.application;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;

import com.mapmeet.api.domain.category.domain.Category;
import com.mapmeet.api.domain.category.repository.CategoryRepository;
import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.meeting.domain.MeetingSchedule;
import com.mapmeet.api.domain.meeting.domain.Participation;
import com.mapmeet.api.domain.meeting.repository.MeetingRepository;
import com.mapmeet.api.domain.meeting.repository.ParticipationRepository;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.domain.member.repository.MemberRepository;
import com.mapmeet.api.domain.place.domain.Place;
import com.mapmeet.api.domain.place.repository.PlaceRepository;
import com.mapmeet.api.global.error.ApiException;
import com.mapmeet.api.global.error.ErrorCode;
import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 모임 개설. 모임과 방장 참가 행(승인 상태, 정원에 포함)을 함께 만든다 */
@Service
@RequiredArgsConstructor
public class MeetingCreateService {

	private final Clock clock;

	private final MemberRepository memberRepository;

	private final PlaceRepository placeRepository;

	private final CategoryRepository categoryRepository;

	private final MeetingRepository meetingRepository;

	private final ParticipationRepository participationRepository;

	@Transactional
	public long create(MeetingCreateCommand command) {
		Member host = this.memberRepository.findById(command.hostId()).orElseThrow();
		if (!command.condition().allows(host.getGender(), host.getBirthDate(), LocalDate.now(this.clock))) {
			throw new ApiException(ErrorCode.HOST_NOT_ELIGIBLE);
		}

		Place place = this.placeRepository.findByIdAndActiveTrue(command.placeId())
			.orElseThrow(() -> new ApiException(ErrorCode.PLACE_NOT_FOUND));
		Category category = this.categoryRepository.findByIdAndActiveTrue(command.categoryId())
			.orElseThrow(() -> new ApiException(ErrorCode.CATEGORY_NOT_FOUND));
		LocalDateTime now = LocalDateTime.now(this.clock);
		MeetingSchedule schedule = MeetingSchedule.of(command.meetAt(), command.deadlineHoursBefore(),
				command.checkinStartMinutesBefore(), command.checkinEndMinutesAfter());
		if (schedule.isDeadlinePassedAt(now)) {
			throw new ApiException(ErrorCode.APPLICATION_DEADLINE_PASSED);
		}

		if (schedule.isTooFarFrom(now.toLocalDate())) {
			throw new ApiException(ErrorCode.MEET_AT_TOO_FAR);
		}

		Meeting meeting = Meeting.open(host, place, category, command.title(), command.description(), schedule,
				command.capacity(), command.joinType(), command.condition(), command.kakaoMapUrl());

		this.meetingRepository.save(meeting);
		this.participationRepository.save(Participation.host(meeting));
		return meeting.getId();
	}

}
