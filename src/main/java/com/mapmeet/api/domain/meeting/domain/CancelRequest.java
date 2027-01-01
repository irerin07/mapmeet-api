package com.mapmeet.api.domain.meeting.domain;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

/**
 * 참가자가 있는 모임의 방장 취소 요청. 승인 참가자(방장 제외) 과반수 동의로 승인된다. 집합 2시간 10분 전까지 한 요청이면 2시간 안에 응답하지 않은
 * 참가자를 동의로 본다. 모임당 진행 중 요청은 1개.
 */
@Entity
@Table(name = "cancel_request")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CancelRequest {

	/** 참가자의 응답을 몇 시간 기다리는지 */
	private static final int RESPONSE_HOURS = 2;

	/**
	 * 무응답을 동의로 세려면 끝나는 시각과 집합 시각 사이에 남아야 하는 시간. 더 촉박하면 끝내는 작업이 집합 시각에야 돌아, 동의로 센다고 알린 요청이
	 * 거절될 수 있다 (2027-01-01 사용자 결정)
	 */
	private static final int MINUTES_LEFT_TO_CLOSE = 10;

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "meeting_id", nullable = false)
	private Meeting meeting;

	@Column(nullable = false, length = 500)
	private String reason;

	/** 요청 시점의 승인 참가자 수 (방장 제외) */
	@Column(name = "eligible_count", nullable = false, columnDefinition = "smallint unsigned")
	private int eligibleCount;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, columnDefinition = "enum('PENDING','APPROVED','REJECTED')")
	private CancelRequestStatus status;

	@CreationTimestamp
	@Column(name = "requested_at", nullable = false, updatable = false)
	private LocalDateTime requestedAt;

	/** requested_at + 2시간. 그때가 집합 10분 전을 넘기면 집합 시각 */
	@Column(name = "expires_at", nullable = false)
	private LocalDateTime expiresAt;

	@Column(name = "resolved_at")
	private LocalDateTime resolvedAt;

	public CancelRequest(Meeting meeting, String reason, int eligibleCount, LocalDateTime expiresAt) {
		this.meeting = meeting;
		this.reason = reason;
		this.eligibleCount = eligibleCount;
		this.expiresAt = expiresAt;
		this.status = CancelRequestStatus.PENDING;
	}

	/** 방장이 취소를 요청한다. 요청할 수 있는지는 부르는 쪽이 모임을 잠그고 먼저 확인한다 */
	public static CancelRequest open(Meeting meeting, String reason, LocalDateTime now) {
		LocalDateTime responseDueAt = now.plusHours(RESPONSE_HOURS);
		LocalDateTime lastDueAt = meeting.getMeetAt().minusMinutes(MINUTES_LEFT_TO_CLOSE);
		LocalDateTime expiresAt = responseDueAt.isAfter(lastDueAt) ? meeting.getMeetAt() : responseDueAt;

		return new CancelRequest(meeting, reason, meeting.getApprovedCount() - 1, expiresAt);
	}

	public boolean isExpiredAt(LocalDateTime now) {
		return !now.isBefore(this.expiresAt);
	}

	/** 아직 투표를 받는지. 시간이 다 됐으면 끝내는 작업이 돌기 전이어도 받지 않는다. 늦게 온 표로 결과가 바뀌면 안 된다 */
	public boolean acceptsVotesAt(LocalDateTime now) {
		return this.status == CancelRequestStatus.PENDING && !isExpiredAt(now);
	}

	public boolean isApproved() {
		return this.status == CancelRequestStatus.APPROVED;
	}

	/**
	 * 끝날 때까지 응답하지 않은 참가자를 동의로 세는지. 집합 시각에 끝나는 요청은 세지 않는다. 세면 오지 않은 방장이 무응답을 모아 취소하고 노쇼를
	 * 피할 수 있다
	 */
	public boolean countsSilenceAsAgreement() {
		return this.expiresAt.isBefore(this.meeting.getMeetAt());
	}

	/** 지금까지의 표로 승인하거나 거절한다. 아직 과반이 정해지지 않았고 시간이 남았으면 그대로 둔다 */
	public void settle(CancelTally tally, LocalDateTime now) {
		CancelRequestStatus result = isExpiredAt(now) ? resultAtExpiry(tally, now) : tally.result();
		if (result == CancelRequestStatus.PENDING) {
			return;
		}

		this.status = result;
		this.resolvedAt = now;
	}

	/**
	 * 집합 시각이 됐으면 그 전에 끝난 요청이라도 거절한다. 끝내는 작업은 1분마다 돌고 밀릴 수도 있어, 이미 모인 사람들의 모임을 무응답으로 취소하게
	 * 된다 (2027-01-01 사용자 결정). 그사이 모임이 종료됐으면 취소할 모임이 없으므로 역시 거절로 닫는다
	 */
	private CancelRequestStatus resultAtExpiry(CancelTally tally, LocalDateTime now) {
		if (!this.meeting.isActive() || this.meeting.hasStartedAt(now)) {
			return CancelRequestStatus.REJECTED;
		}

		return tally.withSilenceAgreed().result();
	}

}
