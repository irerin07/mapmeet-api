package com.mapmeet.api.domain.meeting.application;

import java.time.Clock;
import java.time.LocalDateTime;

import com.mapmeet.api.domain.category.application.CategoryReader;
import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.meeting.domain.MeetingEdit;
import com.mapmeet.api.domain.meeting.repository.MeetingRepository;
import com.mapmeet.api.domain.member.application.MemberLock;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.domain.place.application.PlaceReader;
import com.mapmeet.api.global.error.ApiException;
import com.mapmeet.api.global.error.ErrorCode;
import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 모임 수정. 방장만, 집합 시각 전까지 고칠 수 있다. 승인된 참가자가 있으면 설명과 정원만 바꿀 수 있다 */
@Service
@RequiredArgsConstructor
public class MeetingEditService {

	private final Clock clock;

	private final MemberLock memberLock;

	private final PlaceReader placeReader;

	private final CategoryReader categoryReader;

	private final MeetingRepository meetingRepository;

	@Transactional
	public void edit(MeetingEditCommand command) {
		LocalDateTime now = LocalDateTime.now(this.clock);
		// 트랜잭션의 첫 DB 읽기여야 한다 (MemberLock 참고). 이 앞에 조회를 넣지 않는다
		Member member = this.memberLock.lockActive(command.memberId());
		Meeting meeting = this.meetingRepository.findById(command.meetingId())
			.orElseThrow(() -> new ApiException(ErrorCode.MEETING_NOT_FOUND));

		if (!meeting.isHostedBy(member)) {
			throw new ApiException(ErrorCode.NOT_MEETING_HOST);
		}

		if (!meeting.isEditableAt(now)) {
			throw new ApiException(ErrorCode.MEETING_NOT_EDITABLE);
		}

		MeetingEdit edit = toEdit(command);

		if (meeting.hasApprovedParticipants() && meeting.isChangedBeyondDescriptionAndCapacity(edit)) {
			throw new ApiException(ErrorCode.MEETING_HAS_PARTICIPANTS);
		}

		if (!meeting.canChangeCapacityTo(edit.capacity())) {
			throw new ApiException(ErrorCode.CAPACITY_BELOW_APPROVED);
		}

		meeting.edit(edit);
	}

	private MeetingEdit toEdit(MeetingEditCommand command) {
		return new MeetingEdit(this.placeReader.getActive(command.placeId()),
				this.categoryReader.getActive(command.categoryId()), command.title(), command.description(),
				command.schedule(), command.capacity(), command.joinType(), command.condition(), command.kakaoMapUrl());
	}

}
