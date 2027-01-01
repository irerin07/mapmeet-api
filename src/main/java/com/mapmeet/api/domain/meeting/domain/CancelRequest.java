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
 * 참가자가 있는 모임의 방장 취소 요청. 승인 참가자(방장 제외) 과반수 동의로 승인되고, 요청 후 2시간 안에 응답하지 않은 참가자는 동의로 본다. 모임당
 * 진행 중 요청은 1개.
 */
@Entity
@Table(name = "cancel_request")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CancelRequest {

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

	/** requested_at + 2시간 */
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

}
