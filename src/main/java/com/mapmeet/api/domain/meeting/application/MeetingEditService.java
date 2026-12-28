package com.mapmeet.api.domain.meeting.application;

import java.time.Clock;
import java.time.LocalDateTime;

import com.mapmeet.api.domain.category.application.CategoryReader;
import com.mapmeet.api.domain.category.domain.Category;
import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.meeting.domain.MeetingEdit;
import com.mapmeet.api.domain.meeting.domain.MeetingSchedule;
import com.mapmeet.api.domain.meeting.repository.MeetingRepository;
import com.mapmeet.api.domain.meeting.repository.ParticipationRepository;
import com.mapmeet.api.domain.member.application.MemberLock;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.domain.place.application.PlaceReader;
import com.mapmeet.api.domain.place.domain.Place;
import com.mapmeet.api.global.error.ApiException;
import com.mapmeet.api.global.error.ErrorCode;
import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionOperations;

/** 모임 수정. 방장만, 집합 시각 전까지 고칠 수 있다. 승인된 참가자가 있으면 설명과 정원만 바꿀 수 있다 */
@Service
@RequiredArgsConstructor
public class MeetingEditService {

	private final Clock clock;

	private final MemberLock memberLock;

	private final MeetingLock meetingLock;

	private final HostCheck hostCheck;

	private final PlaceReader placeReader;

	private final CategoryReader categoryReader;

	private final MeetingRepository meetingRepository;

	private final ParticipationRepository participationRepository;

	private final ApplicationAutoRejectService applicationAutoRejectService;

	private final TransactionOperations transactionOperations;

	/**
	 * 신청 마감이 지났으면 남은 승인 대기 신청부터 자동 거절한다. 일정을 미루면 이미 거절됐어야 할 신청이 되살아나기 때문이다. 자동 거절은 신청자의
	 * 회원 행부터 잠그므로 모임을 잠그기 전에 따로 끝낸다. 수정이 거부돼도 거절은 남으므로 방장의 요청일 때만 한다. 방장이 아니면 수정하면서 403으로
	 * 거부한다
	 */
	public void edit(MeetingEditCommand command) {
		LocalDateTime now = LocalDateTime.now(this.clock);

		if (this.hostCheck.isActiveHost(command.memberId(), command.meetingId())) {
			this.applicationAutoRejectService.rejectOverdueOf(command.meetingId(), now);
		}

		this.transactionOperations.executeWithoutResult((status) -> edit(command, now));
	}

	private void edit(MeetingEditCommand command, LocalDateTime now) {
		// 트랜잭션의 첫 DB 읽기여야 한다 (MemberLock 참고). 이 앞에 조회를 넣지 않는다
		Member member = this.memberLock.lockActive(command.memberId());
		Meeting meeting = this.meetingLock.lock(command.meetingId());

		if (!meeting.isHostedBy(member)) {
			throw new ApiException(ErrorCode.NOT_MEETING_HOST);
		}

		if (!meeting.isEditableAt(now)) {
			throw new ApiException(ErrorCode.MEETING_NOT_EDITABLE);
		}

		MeetingEdit edit = toEdit(meeting, command);

		if (meeting.hasApprovedParticipants() && meeting.isChangedBeyondDescriptionAndCapacity(edit)) {
			throw new ApiException(ErrorCode.MEETING_HAS_PARTICIPANTS);
		}

		if (!meeting.canChangeCapacityTo(edit.capacity())) {
			throw new ApiException(ErrorCode.CAPACITY_BELOW_APPROVED);
		}

		if (!edit.condition()
			.allows(member.getGender(), member.getBirthDate(), edit.schedule().meetAt().toLocalDate())) {
			throw new ApiException(ErrorCode.HOST_NOT_ELIGIBLE);
		}

		if (!meeting.schedule().equals(edit.schedule())) {
			checkNewSchedule(meeting, edit.schedule(), now);
		}

		meeting.edit(edit);
	}

	/** 바꾸지 않는 장소·카테고리는 그 사이 숨겨졌어도 그대로 둔다. 설명만 고치려는데 장소를 다시 고르라고 할 수는 없다 */
	private MeetingEdit toEdit(Meeting meeting, MeetingEditCommand command) {
		Place place = meeting.getPlace();
		if (!place.getId().equals(command.placeId())) {
			place = this.placeReader.getActive(command.placeId());
		}

		Category category = meeting.getCategory();
		if (!category.getId().equals(command.categoryId())) {
			category = this.categoryReader.getActive(command.categoryId());
		}

		return new MeetingEdit(place, category, command.title(), command.description(), command.schedule(),
				command.capacity(), command.joinType(), command.condition(), command.kakaoMapUrl());
	}

	/** 바꾼 일정은 새로 여는 모임과 같은 기준으로 본다. 바꾸지 않았으면 신청 마감이 지난 뒤에도 다른 항목을 고칠 수 있다 */
	private void checkNewSchedule(Meeting meeting, MeetingSchedule schedule, LocalDateTime now) {
		if (schedule.isDeadlinePassedAt(now)) {
			throw new ApiException(ErrorCode.APPLICATION_DEADLINE_PASSED);
		}

		if (schedule.isTooFarFrom(now.toLocalDate())) {
			throw new ApiException(ErrorCode.MEET_AT_TOO_FAR);
		}

		// 집합 시각이 그대로면 이 모임 자신이 걸리므로 보지 않는다
		if (!meeting.getMeetAt().equals(schedule.meetAt())
				&& this.meetingRepository.existsActiveHostedMeetingAt(meeting.getHost().getId(), schedule.meetAt())) {
			throw new ApiException(ErrorCode.HOST_SCHEDULE_CONFLICT);
		}

		// 자동 거절하지 못했거나, 마감 직전에 보낸 신청이 그 뒤에 저장됐다. 다시 보내면 거절한 뒤 바꾼다.
		// 잠금을 기다리는 사이 마감이 지났을 수 있어 요청을 받은 시각이 아니라 지금 시각으로 본다
		LocalDateTime lockedAt = LocalDateTime.now(this.clock);
		if (!this.participationRepository.findOverdueApplicationsOf(meeting.getId(), lockedAt).isEmpty()) {
			throw new ApiException(ErrorCode.REQUEST_IN_PROGRESS);
		}
	}

}
