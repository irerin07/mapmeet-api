package com.mapmeet.api.domain.meeting.application;

import java.time.LocalDateTime;
import java.util.List;

import com.mapmeet.api.domain.meeting.repository.ParticipationRepository;
import com.mapmeet.api.domain.member.application.UnfinishedMeetingChecker;
import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Component;

/** 회원에게 아직 끝나지 않은 모임이 있는지 알려 준다 */
@Component
@RequiredArgsConstructor
class UnfinishedMeetingReader implements UnfinishedMeetingChecker {

	private final MeetingLock meetingLock;

	private final ParticipationRepository participationRepository;

	@Override
	public List<Long> findMeetingIdsWithOverdueApplication(long memberId, LocalDateTime now) {
		return this.participationRepository.findMeetingIdsWithOverdueApplicationOf(memberId, now);
	}

	@Override
	public void lockMeetings(List<Long> meetingIds) {
		meetingIds.forEach(this.meetingLock::lockShared);
	}

	@Override
	public boolean hasUnfinishedMeeting(long memberId, LocalDateTime now) {
		return this.participationRepository.existsUnfinished(memberId, now);
	}

}
