package com.mapmeet.api.domain.sanction.domain;

import java.time.LocalDateTime;

import com.mapmeet.api.domain.meeting.domain.Participation;
import com.mapmeet.api.domain.member.domain.Member;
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

/**
 * 위반 원장. 최근 90일, 취소되지 않은 건으로 노쇼 환산 횟수를 센다: 노쇼 + 방장 노쇼 + 취소 이의 인정 + ⌊늦은 취소 ÷ 3⌋. 참가 1건당
 * 유형별 1번.
 */
@Entity
@Table(name = "penalty_event")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PenaltyEvent {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "member_id", nullable = false)
	private Member member;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, columnDefinition = "enum('NO_SHOW','HOST_NO_SHOW','LATE_CANCEL','HOST_CANCEL')")
	private PenaltyType type;

	/** HOST_CANCEL은 방장 참가 행에 기록한다 */
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "participation_id", nullable = false)
	private Participation participation;

	@Column(name = "occurred_at", nullable = false)
	private LocalDateTime occurredAt;

	/** 이의가 받아들여져 취소된 시각 */
	@Column(name = "revoked_at")
	private LocalDateTime revokedAt;

	public PenaltyEvent(Member member, PenaltyType type, Participation participation, LocalDateTime occurredAt) {
		this.member = member;
		this.type = type;
		this.participation = participation;
		this.occurredAt = occurredAt;
	}

}
