package com.mapmeet.api.domain.sanction.domain;

import java.time.LocalDateTime;

import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.domain.report.domain.Report;
import com.mapmeet.api.global.common.BaseCreatedEntity;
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
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 실제로 내려진 제재. 기간 제한(7일·30일·개설 7일)은 종료 시각이 있어야 하고, 경고·영구 정지는 종료 시각이
 * 없다(ck_sanction_period).
 */
@Entity
@Table(name = "sanction")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Sanction extends BaseCreatedEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "member_id", nullable = false)
	private Member member;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false,
			columnDefinition = "enum('WARNING','RESTRICT_7D','RESTRICT_30D','BAN','CREATE_RESTRICT_7D')")
	private SanctionType type;

	/** 단계 제재를 촉발한 위반 */
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "penalty_event_id")
	private PenaltyEvent penaltyEvent;

	/** 영구 정지 근거 신고. 신고가 파기되면 비워진다 */
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "report_id")
	private Report report;

	@Column(name = "starts_at", nullable = false)
	private LocalDateTime startsAt;

	@Column(name = "ends_at")
	private LocalDateTime endsAt;

	/** 이의 제기로 취소된 시각 */
	@Column(name = "revoked_at")
	private LocalDateTime revokedAt;

	/** 운영자가 내린 경우 */
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "issued_by")
	private Member issuedBy;

	@Column(length = 500)
	private String reason;

	@Builder
	private Sanction(Member member, SanctionType type, PenaltyEvent penaltyEvent, Report report, LocalDateTime startsAt,
			LocalDateTime endsAt, Member issuedBy, String reason) {
		this.member = member;
		this.type = type;
		this.penaltyEvent = penaltyEvent;
		this.report = report;
		this.startsAt = startsAt;
		this.endsAt = endsAt;
		this.issuedBy = issuedBy;
		this.reason = reason;
	}

	/** 동의 취소가 잦은 방장의 7일 개설 제한. 참가는 막지 않고 단계 제재로 세지 않는다 */
	public static Sanction createRestriction(Member host, LocalDateTime startsAt, LocalDateTime endsAt) {
		return Sanction.builder()
			.member(host)
			.type(SanctionType.CREATE_RESTRICT_7D)
			.startsAt(startsAt)
			.endsAt(endsAt)
			.build();
	}

}
