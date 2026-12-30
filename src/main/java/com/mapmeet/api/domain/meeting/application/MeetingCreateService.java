package com.mapmeet.api.domain.meeting.application;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Optional;

import com.mapmeet.api.domain.category.application.CategoryReader;
import com.mapmeet.api.domain.category.domain.Category;
import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.meeting.domain.MeetingSchedule;
import com.mapmeet.api.domain.meeting.domain.Participation;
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
import org.springframework.transaction.annotation.Transactional;

/** 모임 개설. 모임과 방장 참가 행(승인 상태, 정원에 포함)을 함께 만든다 */
@Service
@RequiredArgsConstructor
public class MeetingCreateService {

	/** 한 회원이 동시에 진행할 수 있는 모임 수 (모집중·마감이면서 체크인 마감 전) */
	private static final int MAX_ACTIVE_HOSTED_MEETINGS = 3;

	private final Clock clock;

	private final MemberLock memberLock;

	private final HostScheduleGuard hostScheduleGuard;

	private final PlaceReader placeReader;

	private final CategoryReader categoryReader;

	private final MeetingRepository meetingRepository;

	private final ParticipationRepository participationRepository;

	@Transactional
	public long create(MeetingCreateCommand command) {
		LocalDateTime now = LocalDateTime.now(this.clock);
		// 트랜잭션의 첫 DB 읽기여야 한다 (MemberLock 참고). 이 앞에 조회를 넣지 않는다
		Member host = this.memberLock.lockActive(command.hostId());

		// 회원 행을 잠근 뒤 찾으므로 같은 키의 동시 요청도 앞 요청이 커밋한 모임을 본다. 재전송은 다른 검사(3개 제한 등) 전에 처음 결과를
		// 돌려준다. 내용을 바꿔 보냈으면 바뀐 내용이 저장된 줄 알지 않게 오류로 답한다
		String contentHash = command.contentHash();
		Optional<Meeting> alreadyCreated = this.meetingRepository.findByCreateRequestKey(host.getId(),
				command.createRequestKey());
		if (alreadyCreated.isPresent()) {
			if (!alreadyCreated.get().isCreatedFrom(contentHash)) {
				throw new ApiException(ErrorCode.IDEMPOTENCY_KEY_REUSED);
			}

			return alreadyCreated.get().getId();
		}

		checkCanCreate(host, now);
		this.hostScheduleGuard.checkFree(host.getId(), command.meetAt());

		if (!command.condition().allows(host.getGender(), host.getBirthDate(), command.meetAt().toLocalDate())) {
			throw new ApiException(ErrorCode.HOST_NOT_ELIGIBLE);
		}

		Place place = this.placeReader.getActive(command.placeId());
		Category category = this.categoryReader.getActive(command.categoryId());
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
				command.createRequestKey(), contentHash);

		this.hostScheduleGuard.save(meeting);
		this.participationRepository.save(Participation.host(meeting));
		return meeting.getId();
	}

	/** 영구 정지, 참가 제한(7일·30일, 참가와 개설을 모두 막음), 개설 제한(과도한 생성·취소) 중이면 열 수 없다 */
	private void checkCanCreate(Member host, LocalDateTime now) {
		if (host.isBanned()) {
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
