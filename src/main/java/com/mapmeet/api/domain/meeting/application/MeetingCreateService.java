package com.mapmeet.api.domain.meeting.application;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Optional;

import com.mapmeet.api.domain.category.domain.Category;
import com.mapmeet.api.domain.category.repository.CategoryRepository;
import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.meeting.domain.MeetingSchedule;
import com.mapmeet.api.domain.meeting.domain.Participation;
import com.mapmeet.api.domain.meeting.repository.MeetingRepository;
import com.mapmeet.api.domain.meeting.repository.ParticipationRepository;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.domain.member.domain.MemberStatus;
import com.mapmeet.api.domain.member.repository.MemberRepository;
import com.mapmeet.api.domain.place.domain.Place;
import com.mapmeet.api.domain.place.repository.PlaceRepository;
import com.mapmeet.api.global.error.ApiException;
import com.mapmeet.api.global.error.ErrorCode;
import lombok.RequiredArgsConstructor;

import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 모임 개설. 모임과 방장 참가 행(승인 상태, 정원에 포함)을 함께 만든다 */
@Service
@RequiredArgsConstructor
public class MeetingCreateService {

	/** 한 회원이 동시에 진행할 수 있는 모임 수 (모집중·마감이면서 체크인 마감 전) */
	private static final int MAX_ACTIVE_HOSTED_MEETINGS = 3;

	private final Clock clock;

	private final MemberRepository memberRepository;

	private final PlaceRepository placeRepository;

	private final CategoryRepository categoryRepository;

	private final MeetingRepository meetingRepository;

	private final ParticipationRepository participationRepository;

	@Transactional
	public long create(MeetingCreateCommand command) {
		LocalDateTime now = LocalDateTime.now(this.clock);
		Member host = lockHost(command.hostId());

		// 회원 행을 잠근 뒤 찾으므로 같은 키의 동시 요청도 앞 요청이 커밋한 모임을 본다. 재전송은 다른 검사(3개 제한 등) 전에 처음 결과를
		// 돌려준다
		Optional<Long> alreadyCreated = this.meetingRepository.findIdByCreateRequestKey(host.getId(),
				command.createRequestKey());
		if (alreadyCreated.isPresent()) {
			return alreadyCreated.get();
		}

		checkCanCreate(host, now);
		if (this.meetingRepository.existsActiveHostedMeetingAt(host.getId(), command.meetAt())) {
			throw new ApiException(ErrorCode.HOST_SCHEDULE_CONFLICT);
		}

		if (!command.condition().allows(host.getGender(), host.getBirthDate(), command.meetAt().toLocalDate())) {
			throw new ApiException(ErrorCode.HOST_NOT_ELIGIBLE);
		}

		Place place = this.placeRepository.findByIdAndActiveTrue(command.placeId())
			.orElseThrow(() -> new ApiException(ErrorCode.PLACE_NOT_FOUND));
		Category category = this.categoryRepository.findByIdAndActiveTrue(command.categoryId())
			.orElseThrow(() -> new ApiException(ErrorCode.CATEGORY_NOT_FOUND));
		MeetingSchedule schedule = MeetingSchedule.of(command.meetAt(), command.deadlineHoursBefore(),
				command.checkinStartMinutesBefore(), command.checkinEndMinutesAfter());
		if (schedule.isDeadlinePassedAt(now)) {
			throw new ApiException(ErrorCode.APPLICATION_DEADLINE_PASSED);
		}

		if (schedule.isTooFarFrom(now.toLocalDate())) {
			throw new ApiException(ErrorCode.MEET_AT_TOO_FAR);
		}

		Meeting meeting = Meeting.open(host, place, category, command.title(), command.description(), schedule,
				command.capacity(), command.joinType(), command.condition(), command.kakaoMapUrl(),
				command.createRequestKey());

		this.meetingRepository.save(meeting);
		this.participationRepository.save(Participation.host(meeting));
		return meeting.getId();
	}

	/**
	 * 방장 회원 행을 잠근다. 같은 회원의 앞 요청이 3초 넘게 잠금을 쥐고 있으면 기다리지 않고 409로 돌려보낸다 (화면은 같은 멱등키로 다시 보내면
	 * 된다)
	 */
	private Member lockHost(long hostId) {
		try {
			return this.memberRepository.findByIdForUpdate(hostId)
				.filter((member) -> member.getStatus() != MemberStatus.WITHDRAWN)
				.orElseThrow(() -> new ApiException(ErrorCode.UNAUTHORIZED));
		}
		catch (PessimisticLockingFailureException ex) {
			throw new ApiException(ErrorCode.REQUEST_IN_PROGRESS);
		}
	}

	/** 영구 정지, 참가 제한(7일·30일, 참가와 개설을 모두 막음), 개설 제한(과도한 생성·취소) 중이면 열 수 없다 */
	private void checkCanCreate(Member host, LocalDateTime now) {
		if (host.getStatus() == MemberStatus.BANNED) {
			throw new ApiException(ErrorCode.BANNED_MEMBER);
		}

		if (host.isRestrictedAt(now)) {
			throw new ApiException(ErrorCode.MEMBER_RESTRICTED);
		}

		if (host.isCreateRestrictedAt(now)) {
			throw new ApiException(ErrorCode.CREATE_RESTRICTED);
		}

		if (this.meetingRepository.countActiveHostedMeetings(host.getId(), now) >= MAX_ACTIVE_HOSTED_MEETINGS) {
			throw new ApiException(ErrorCode.ACTIVE_MEETING_LIMIT);
		}
	}

}
