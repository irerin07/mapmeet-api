package com.mapmeet.api.domain.report.domain;

import java.time.LocalDateTime;

import com.mapmeet.api.domain.chat.domain.ChatMessage;
import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.meeting.domain.Participation;
import com.mapmeet.api.domain.member.domain.Member;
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
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 신고와 이의 제기. 대상은 회원·모임·메시지·참가 중 정확히 하나(ck_report_one_target). 출석 이의는 참가 기록, 취소 이의는 모임이
 * 대상이고 각각 1번만 가능하다. 생성은 대상별 정적 팩터리로만 해서 대상 규칙을 코드에서도 지킨다.
 */
@Entity
@Table(name = "report")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Report extends BaseCreatedEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "reporter_id", nullable = false)
	private Member reporter;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, columnDefinition = "enum('GENERAL','ATTENDANCE_APPEAL','CANCEL_APPEAL')")
	private ReportType type;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "target_member_id")
	private Member targetMember;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "target_meeting_id")
	private Meeting targetMeeting;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "target_message_id")
	private ChatMessage targetMessage;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "target_participation_id")
	private Participation targetParticipation;

	@Enumerated(EnumType.STRING)
	@Column(name = "reason_code", columnDefinition = "enum('SPAM','HARASSMENT','SOLICITATION','FALSE_PURPOSE','OTHER')")
	private ReportReasonCode reasonCode;

	@Column(nullable = false, columnDefinition = "text")
	private String content;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, columnDefinition = "enum('RECEIVED','IN_REVIEW','RESOLVED')")
	private ReportStatus status;

	@Enumerated(EnumType.STRING)
	@Column(columnDefinition = "enum('ACTION_TAKEN','DISMISSED','ATTENDANCE_CORRECTED','NO_SHOW_UPHELD')")
	private ReportResult result;

	/** 신고자에게 보이는 처리 결과 */
	@Column(name = "result_note", length = 500)
	private String resultNote;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "handled_by")
	private Member handledBy;

	@Column(name = "resolved_at")
	private LocalDateTime resolvedAt;

	private Report(Member reporter, ReportType type, ReportReasonCode reasonCode, String content) {
		this.reporter = reporter;
		this.type = type;
		this.reasonCode = reasonCode;
		this.content = content;
		this.status = ReportStatus.RECEIVED;
	}

	public static Report againstMember(Member reporter, Member target, ReportReasonCode reasonCode, String content) {
		Report report = new Report(reporter, ReportType.GENERAL, reasonCode, content);
		report.targetMember = target;
		return report;
	}

	public static Report againstMeeting(Member reporter, Meeting target, ReportReasonCode reasonCode, String content) {
		Report report = new Report(reporter, ReportType.GENERAL, reasonCode, content);
		report.targetMeeting = target;
		return report;
	}

	public static Report againstMessage(Member reporter, ChatMessage target, ReportReasonCode reasonCode,
			String content) {
		Report report = new Report(reporter, ReportType.GENERAL, reasonCode, content);
		report.targetMessage = target;
		return report;
	}

	/** 노쇼 판정에 대한 이의. 체크인 마감 후 48시간 안에만 (애플리케이션에서 검사) */
	public static Report attendanceAppeal(Member reporter, Participation target, String content) {
		Report report = new Report(reporter, ReportType.ATTENDANCE_APPEAL, null, content);
		report.targetParticipation = target;
		return report;
	}

	/** 방장의 모임 취소에 대한 이의 */
	public static Report cancelAppeal(Member reporter, Meeting target, String content) {
		Report report = new Report(reporter, ReportType.CANCEL_APPEAL, null, content);
		report.targetMeeting = target;
		return report;
	}

}
