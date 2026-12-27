package com.mapmeet.api.domain.meeting.domain;

import java.time.LocalDateTime;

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
import org.hibernate.annotations.CreationTimestamp;

/**
 * 참가 신청 1번 = 1행. 거절·취소 뒤 다시 신청하면 새 행으로 이력을 남긴다. DB가 막는 것: 모임당 방장 1명, 진행 중 신청은 회원·모임당 1개,
 * 방장이 거절한 모임 재신청과 같은 모임 4번째 신청(trg_participation_reapply).
 */
@Entity
@Table(name = "participation")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Participation {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "meeting_id", nullable = false)
	private Meeting meeting;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "member_id", nullable = false)
	private Member member;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, columnDefinition = "enum('HOST','PARTICIPANT')")
	private ParticipationRole role;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, columnDefinition = "enum('REQUESTED','APPROVED','REJECTED','CANCELED')")
	private ParticipationStatus status;

	/** 신청 마감 때 승인 대기 상태라 자동 거절됨 */
	@Column(name = "auto_rejected", nullable = false)
	private boolean autoRejected;

	/** 취소 기한 뒤 취소 */
	@Column(name = "late_cancel", nullable = false)
	private boolean lateCancel;

	@Enumerated(EnumType.STRING)
	@Column(columnDefinition = "enum('ATTENDED','NO_SHOW','APPEALING','CORRECTED','HOST_ABSENT')")
	private Attendance attendance;

	@Column(name = "checked_in_at")
	private LocalDateTime checkedInAt;

	/** 체크인 시 장소까지 거리(m). 좌표 원본은 저장하지 않는다 */
	@Column(name = "checkin_distance_m", columnDefinition = "smallint unsigned")
	private Integer checkinDistanceM;

	@CreationTimestamp
	@Column(name = "requested_at", nullable = false, updatable = false)
	private LocalDateTime requestedAt;

	@Column(name = "decided_at")
	private LocalDateTime decidedAt;

	@Column(name = "canceled_at")
	private LocalDateTime canceledAt;

	private Participation(Meeting meeting, Member member, ParticipationRole role, ParticipationStatus status) {
		this.meeting = meeting;
		this.member = member;
		this.role = role;
		this.status = status;
	}

	/** 모임을 만들 때 함께 넣는 방장 행 (정원에 포함) */
	public static Participation host(Meeting meeting) {
		return new Participation(meeting, meeting.getHost(), ParticipationRole.HOST, ParticipationStatus.APPROVED);
	}

	/** 참가 신청. 바로 입장 모임은 정원 확인 뒤 승인 상태로 넣는다 */
	public static Participation request(Meeting meeting, Member member) {
		ParticipationStatus status = meeting.getJoinType() == JoinType.INSTANT ? ParticipationStatus.APPROVED
				: ParticipationStatus.REQUESTED;
		return new Participation(meeting, member, ParticipationRole.PARTICIPANT, status);
	}

	/** 방장의 승인·거절을 기다리는 신청인지 */
	public boolean isPending() {
		return this.status == ParticipationStatus.REQUESTED;
	}

	/** 신청 마감 시각이 됐는데 아직 승인 대기인지. 자동 거절 작업이 돌기 전이어도 이미 거절된 것으로 본다 */
	public boolean isOverdueAt(LocalDateTime now) {
		return isPending() && this.meeting.isApplicationClosed(now);
	}

	/** 승인 대기인지는 부르는 쪽이 먼저 확인하고, 모임의 승인 인원도 함께 올린다 */
	public void approve(LocalDateTime now) {
		this.status = ParticipationStatus.APPROVED;
		this.decidedAt = now;
	}

	/** 방장이 거절한다. 승인 대기인지는 부르는 쪽이 먼저 확인한다 */
	public void reject(LocalDateTime now) {
		this.status = ParticipationStatus.REJECTED;
		this.decidedAt = now;
	}

	/** 신청 마감 때까지 승인받지 못한 신청을 거절한다. 방장의 거절과 달리 다시 신청할 수 있다. 승인 대기인지는 부르는 쪽이 먼저 확인한다 */
	public void rejectAutomatically(LocalDateTime now) {
		reject(now);
		this.autoRejected = true;
	}

	/**
	 * 참가자가 신청이나 참가를 취소한다. 취소 기한(= 신청 마감)이 지났으면 늦은 취소다. 취소할 수 있는지는 부르는 쪽이 먼저 확인하고, 승인된
	 * 참가였으면 모임의 승인 인원도 함께 내린다
	 */
	public void cancel(LocalDateTime now) {
		this.status = ParticipationStatus.CANCELED;
		this.canceledAt = now;
		this.lateCancel = this.meeting.isApplicationClosed(now);
	}

}
