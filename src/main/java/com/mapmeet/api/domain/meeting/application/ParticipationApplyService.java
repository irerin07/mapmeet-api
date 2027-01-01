package com.mapmeet.api.domain.meeting.application;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Optional;

import com.mapmeet.api.domain.meeting.domain.ApplicationHistory;
import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.meeting.domain.Participation;
import com.mapmeet.api.domain.meeting.repository.CancelRequestRepository;
import com.mapmeet.api.domain.meeting.repository.MeetingRepository;
import com.mapmeet.api.domain.meeting.repository.ParticipationRepository;
import com.mapmeet.api.domain.member.application.MemberLock;
import com.mapmeet.api.domain.member.application.MemberReader;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.global.error.ApiException;
import com.mapmeet.api.global.error.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.hibernate.exception.ConstraintViolationException;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionOperations;

/** 참가 신청. 승인제 모임이면 승인 대기로 남고, 바로 입장 모임이면 그 자리에서 승인되어 정원에 든다 */
@Service
@RequiredArgsConstructor
public class ParticipationApplyService {

	private final Clock clock;

	private final MemberReader memberReader;

	private final MemberLock memberLock;

	private final MeetingLock meetingLock;

	private final MeetingRepository meetingRepository;

	private final ParticipationRepository participationRepository;

	private final CancelRequestRepository cancelRequestRepository;

	private final TransactionOperations transactionOperations;

	/**
	 * 잠그지 않고 먼저 확인해 안 되는 신청을 거른 뒤, 저장하면서 바뀐 것이 없는지 다시 확인한다. 바로 입장 모임인지 알아야 모임을 어떻게 잠글지 정할
	 * 수 있다. 트랜잭션을 나누는 까닭은 앞의 조회가 본 옛 값을 잠근 뒤에도 계속 보게 되기 때문이다
	 */
	public Participation apply(long memberId, long meetingId) {
		LocalDateTime now = LocalDateTime.now(this.clock);
		boolean takesSeat = Boolean.TRUE
			.equals(this.transactionOperations.execute((status) -> checkBeforeSaving(memberId, meetingId, now)));
		boolean reapplies = this.participationRepository.existsByMeetingIdAndMemberId(meetingId, memberId);

		return save(memberId, meetingId, takesSeat, reapplies, now)
			// 기다리는 사이 바로 입장으로 바뀌었다. 자리를 차지할 수 있게 다시 잠근다
			.or(() -> save(memberId, meetingId, true, reapplies, now))
			.orElseThrow(() -> new IllegalStateException("자리를 차지할 수 있게 잠갔는데 신청을 저장하지 못했다"));
	}

	/** 신청할 수 없으면 이유를 알리고, 할 수 있으면 신청과 함께 자리를 차지하는 모임인지 돌려준다 */
	private boolean checkBeforeSaving(long memberId, long meetingId, LocalDateTime now) {
		Meeting meeting = this.meetingRepository.findById(meetingId)
			.orElseThrow(() -> new ApiException(ErrorCode.MEETING_NOT_FOUND));
		Member member = this.memberReader.getActive(memberId);
		ApplicationHistory history = historyOf(meeting, member, now);

		checkApplicant(meeting, member, now);
		// 모임 상태보다 먼저 본다. 이미 참가한 사람에게 '정원이 찼다'고 알리지 않게 한다
		if (history.isInProgress()) {
			throw new ApiException(ErrorCode.ALREADY_APPLIED);
		}

		checkCanApply(meeting, member, history, now);

		return !Participation.request(meeting, member).isPending();
	}

	/** 저장한 신청. 자리를 차지해야 하는데 그럴 수 있게 잠그지 않았으면 비어 있다 */
	private Optional<Participation> save(long memberId, long meetingId, boolean takesSeat, boolean reapplies,
			LocalDateTime now) {
		return Optional.ofNullable(this.transactionOperations
			.execute((status) -> saveLocked(memberId, meetingId, takesSeat, reapplies, now)));
	}

	/**
	 * 모임 → 회원 순으로 잠근다. 승인제 신청은 모임을 바꾸지 않으므로 신청자끼리 기다리지 않는 공유 잠금이면 된다. 바로 입장은 자리를 차지하므로
	 * 처음부터 혼자 잠근다 (공유 잠금을 쥔 둘이 함께 자리를 차지하려 하면 서로 기다린다).
	 * <p>
	 * 전에 신청한 적이 있는 모임이면 회원을 혼자 잠가 같은 회원의 연타를 한 줄로 세운다. 끝난 신청이 중복 방지 인덱스에 지운 표시로 남아 있으면
	 * DB가 중복을 확인하며 그 자리를 공유 잠금으로 잡아, 연타한 요청끼리 서로 기다리다 교착이 난다
	 * ({@code ParticipationConcurrencyTest}로 재현). 첫 신청은 남은 자리가 없어 해당하지 않는다.
	 * <p>
	 * 신청을 먼저 넣고 이력을 확인한다. 진행 중 신청은 하나뿐이라는 DB 제약이 같은 회원의 다른 신청을 막으므로, 넣은 뒤에 보이는 이력은 더 바뀌지
	 * 않는다. 먼저 확인하면 그사이 다른 신청이 거절돼도 모르고 넣는다. 안 되는 신청이면 넣은 것도 함께 되돌린다
	 */
	private Participation saveLocked(long memberId, long meetingId, boolean takesSeat, boolean reapplies,
			LocalDateTime now) {
		// 넣기 전에는 일반 조회를 하지 않는다. 그 시점의 옛 이력을 계속 보게 된다
		Meeting meeting = takesSeat ? this.meetingLock.lock(meetingId) : this.meetingLock.lockShared(meetingId);
		Member member = reapplies ? this.memberLock.lockActive(memberId) : this.memberLock.lockActiveShared(memberId);
		Participation participation = Participation.request(meeting, member);

		if (!participation.isPending() && !takesSeat) {
			return null;
		}

		checkApplicant(meeting, member, now);
		insert(participation);
		checkCanApply(meeting, member, historyOf(meeting, member, now), now);

		// 승인 대기로 남으면 정원에 세지 않는다. 바로 입장은 지금 자리를 차지한다
		if (!participation.isPending() && this.meetingRepository.takeSeat(meetingId) == 0) {
			throw new ApiException(ErrorCode.MEETING_FULL);
		}

		return participation;
	}

	private void insert(Participation participation) {
		try {
			this.participationRepository.saveAndFlush(participation);
		}
		catch (DataIntegrityViolationException ex) {
			throw isAlreadyInProgress(ex) ? new ApiException(ErrorCode.ALREADY_APPLIED) : ex;
		}
	}

	private static boolean isAlreadyInProgress(DataIntegrityViolationException ex) {
		return ex.getCause() instanceof ConstraintViolationException violation
				&& String.valueOf(violation.getConstraintName()).endsWith("uk_participation_active");
	}

	private ApplicationHistory historyOf(Meeting meeting, Member member, LocalDateTime now) {
		return new ApplicationHistory(
				this.participationRepository.findStatusesExceptAutoRejected(meeting.getId(), member.getId(), now));
	}

	/** 방장, 영구 정지, 참가 제한(7일·30일) 중이면 신청할 수 없다. 개설 제한은 참가를 막지 않는다 */
	private static void checkApplicant(Meeting meeting, Member member, LocalDateTime now) {
		if (meeting.isHostedBy(member)) {
			throw new ApiException(ErrorCode.HOST_CANNOT_APPLY);
		}

		if (member.isBanned()) {
			throw new ApiException(ErrorCode.BANNED_MEMBER);
		}

		if (member.isRestrictedAt(now)) {
			throw new ApiException(ErrorCode.MEMBER_RESTRICTED);
		}
	}

	private void checkCanApply(Meeting meeting, Member member, ApplicationHistory history, LocalDateTime now) {
		if (history.isRejected()) {
			throw new ApiException(ErrorCode.REAPPLY_REJECTED);
		}

		if (history.isCancelLimitReached()) {
			throw new ApiException(ErrorCode.REAPPLY_CANCEL_LIMIT);
		}

		checkAcceptingApplications(meeting, now);

		if (!meeting.accepts(member)) {
			throw new ApiException(ErrorCode.PARTICIPATION_CONDITION_NOT_MET);
		}

		// 곧 없어질 수 있는 모임에 사람을 들이지 않는다 (2027-01-01 사용자 결정). 기다렸다 다시 신청하라고 알리므로, 기다려도 안 되는
		// 이유를 모두
		// 본 뒤에 확인한다
		if (this.cancelRequestRepository.existsPending(meeting.getId())) {
			throw new ApiException(ErrorCode.CANCEL_REQUEST_IN_PROGRESS);
		}
	}

	/** 승인제 모임도 정원이 차면 모집중이 아니므로 신청을 받지 않는다 */
	private static void checkAcceptingApplications(Meeting meeting, LocalDateTime now) {
		if (!meeting.isActive()) {
			throw new ApiException(ErrorCode.MEETING_NOT_ACTIVE);
		}

		// 지도에는 안 나오지만 모임 주소를 아는 사람이 신청할 수 있다
		if (!meeting.getPlace().isActive()) {
			throw new ApiException(ErrorCode.MEETING_PLACE_HIDDEN);
		}

		if (meeting.isApplicationClosed(now)) {
			throw new ApiException(ErrorCode.APPLICATION_CLOSED);
		}

		if (meeting.isFull()) {
			throw new ApiException(ErrorCode.MEETING_FULL);
		}
	}

}
