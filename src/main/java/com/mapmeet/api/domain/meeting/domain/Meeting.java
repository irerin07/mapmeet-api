package com.mapmeet.api.domain.meeting.domain;

import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;

import com.mapmeet.api.domain.category.domain.Category;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.domain.place.domain.Place;
import com.mapmeet.api.global.common.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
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
 * 모임. 정원(capacity)과 승인 인원(approved_count)은 방장을 포함한다. 승인은 approved_count를 조건부 UPDATE로 올려
 * 정원 초과를 막는다 (엔티티 값을 직접 올리지 않는다).
 */
@Entity
@Table(name = "meeting")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Meeting extends BaseTimeEntity {

	/** 참가자는 집합 몇 분 전까지 참가를 취소할 수 있는지 */
	private static final int PARTICIPATION_CANCEL_CLOSE_MINUTES = 10;

	/** 방장이 종료하지 않은 모임은 집합 시각에서 몇 시간 뒤에 자동 종료하는지 */
	private static final int AUTO_END_HOURS = 48;

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "host_id", nullable = false)
	private Member host;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "place_id", nullable = false)
	private Place place;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "category_id", nullable = false)
	private Category category;

	@Column(nullable = false, length = 100)
	private String title;

	@Column(nullable = false, columnDefinition = "text")
	private String description;

	/** 집합 시간 */
	@Column(name = "meet_at", nullable = false)
	private LocalDateTime meetAt;

	/** 방장 포함 2~999명. null이면 제한 없음 (마감되지 않는다) */
	@Column(columnDefinition = "smallint unsigned")
	private Integer capacity;

	@Column(name = "approved_count", nullable = false, columnDefinition = "smallint unsigned")
	private int approvedCount;

	@Enumerated(EnumType.STRING)
	@Column(name = "join_type", nullable = false, columnDefinition = "enum('APPROVAL','INSTANT')")
	private JoinType joinType;

	@Enumerated(EnumType.STRING)
	@Column(name = "gender_condition", nullable = false, columnDefinition = "enum('ANY','MALE','FEMALE')")
	private GenderCondition genderCondition;

	/** 비어 있으면 연령 무관 */
	@Convert(converter = AgeBandsConverter.class)
	@Column(name = "age_bands", columnDefinition = "set('20S','30S','40S','50_PLUS')")
	private Set<AgeBand> ageBands = EnumSet.noneOf(AgeBand.class);

	/** 참가 취소 기한 = 신청 마감 */
	@Column(name = "cancel_deadline_at", nullable = false)
	private LocalDateTime cancelDeadlineAt;

	@Column(name = "checkin_start_at", nullable = false)
	private LocalDateTime checkinStartAt;

	/** 이 시각에 노쇼를 판정한다 */
	@Column(name = "checkin_end_at", nullable = false)
	private LocalDateTime checkinEndAt;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, columnDefinition = "enum('RECRUITING','FULL','ENDED','CANCELED')")
	private MeetingStatus status;

	/** 노쇼 판정 배치 완료 시각 (중복 실행 방지) */
	@Column(name = "attendance_judged_at")
	private LocalDateTime attendanceJudgedAt;

	/** 방장이 붙여 넣은 카카오맵 링크 */
	@Column(name = "kakao_map_url", length = 500)
	private String kakaoMapUrl;

	/** 개설 요청의 멱등키. 같은 키로 다시 온 요청은 새로 만들지 않고 이 모임을 돌려준다 */
	@Column(name = "create_request_key", length = 36)
	private String createRequestKey;

	/** 모임을 만든 요청 내용의 해시. 모임을 고쳐도 바뀌지 않는다. 이 칸이 생기기 전 모임은 null */
	@Column(name = "create_request_hash", length = 64, columnDefinition = "char(64)")
	private String createRequestHash;

	@Column(name = "ended_at")
	private LocalDateTime endedAt;

	@Column(name = "canceled_at")
	private LocalDateTime canceledAt;

	/** 취소 상태일 때만 값이 있다 (ck_meeting_cancel) */
	@Enumerated(EnumType.STRING)
	@Column(name = "cancel_type", columnDefinition = "enum('NO_PARTICIPANTS','AGREED','ADMIN')")
	private CancelType cancelType;

	@Builder
	private Meeting(Member host, Place place, Category category, String title, String description, LocalDateTime meetAt,
			Integer capacity, JoinType joinType, GenderCondition genderCondition, Set<AgeBand> ageBands,
			LocalDateTime cancelDeadlineAt, LocalDateTime checkinStartAt, LocalDateTime checkinEndAt,
			String kakaoMapUrl, String createRequestKey, String createRequestHash) {
		this.host = host;
		this.place = place;
		this.category = category;
		this.title = title;
		this.description = description;
		this.meetAt = meetAt;
		this.capacity = capacity;
		this.approvedCount = 1;
		this.joinType = joinType == null ? JoinType.APPROVAL : joinType;
		this.genderCondition = genderCondition == null ? GenderCondition.ANY : genderCondition;
		this.ageBands.addAll(ageBands == null ? Set.of() : ageBands);
		this.cancelDeadlineAt = cancelDeadlineAt;
		this.checkinStartAt = checkinStartAt;
		this.checkinEndAt = checkinEndAt;
		this.status = MeetingStatus.RECRUITING;
		this.kakaoMapUrl = kakaoMapUrl;
		this.createRequestKey = createRequestKey;
		this.createRequestHash = createRequestHash;
	}

	/** 방장이 새 모임을 연다. 모집중 상태로 시작하고, 방장은 승인 인원 1명으로 센다 (방장 참가 행은 서비스가 함께 저장한다) */
	public static Meeting open(Member host, Place place, Category category, String title, String description,
			MeetingSchedule schedule, Integer capacity, JoinType joinType, ParticipationCondition condition,
			String kakaoMapUrl, String createRequestKey, String createRequestHash) {
		return Meeting.builder()
			.host(host)
			.place(place)
			.category(category)
			.title(title)
			.description(description)
			.meetAt(schedule.meetAt())
			.capacity(capacity)
			.joinType(joinType)
			.genderCondition(condition.genderCondition())
			.ageBands(condition.ageBands())
			.cancelDeadlineAt(schedule.cancelDeadlineAt())
			.checkinStartAt(schedule.checkinStartAt())
			.checkinEndAt(schedule.checkinEndAt())
			.kakaoMapUrl(kakaoMapUrl)
			.createRequestKey(createRequestKey)
			.createRequestHash(createRequestHash)
			.build();
	}

	/** 신청 마감은 상태로 저장하지 않는다. 신청 마감 시각(= 취소 기한)이 되면 마감이다 */
	public boolean isApplicationClosed(LocalDateTime now) {
		return isApplicationClosed(this.cancelDeadlineAt, now);
	}

	/** 엔티티 없이 조회한 목록 행에도 같은 규칙을 쓴다 */
	public static boolean isApplicationClosed(LocalDateTime cancelDeadlineAt, LocalDateTime now) {
		return !now.isBefore(cancelDeadlineAt);
	}

	/** 같은 멱등키로 다시 온 요청이 이 모임을 만든 요청과 같은 내용인지. 해시가 없는 옛 모임은 비교할 수 없어 같은 요청으로 본다 */
	public boolean isCreatedFrom(String requestHash) {
		return this.createRequestHash == null || this.createRequestHash.equals(requestHash);
	}

	public boolean isHostedBy(Member member) {
		return isHostedBy(member.getId());
	}

	public boolean isHostedBy(long memberId) {
		return this.host.getId() == memberId;
	}

	/** 참가 조건(성별, 모임 날짜 기준 만 나이)에 맞는 회원인지. 신청할 때와 승인할 때 모두 지금 조건으로 본다 */
	public boolean accepts(Member member) {
		return condition().allows(member.getGender(), member.getBirthDate(), this.meetAt.toLocalDate());
	}

	/** 종료·취소되지 않은 모임인지. 정원이 차 마감된 모임도 진행 중이다 */
	public boolean isActive() {
		return this.status == MeetingStatus.RECRUITING || this.status == MeetingStatus.FULL;
	}

	/** 집합 시각이 되면 종료 전이어도 고칠 수 없다. 지난 모임의 날짜를 미래로 바꿔 되살리거나, 이의 검토에 쓸 내용이 바뀌는 것을 막는다 */
	public boolean isEditableAt(LocalDateTime now) {
		return isActive() && now.isBefore(this.meetAt);
	}

	/** 참가 취소는 집합 10분 전까지. 그 시각이 되면 취소할 수 없고, 오지 않으면 노쇼로 판정한다 */
	public boolean isParticipationCancelableAt(LocalDateTime now) {
		return now.isBefore(this.meetAt.minusMinutes(PARTICIPATION_CANCEL_CLOSE_MINUTES));
	}

	/** 방장은 체크인 마감 시각부터 종료할 수 있다. 더 이르면 늦게 온 참가자가 체크인하기 전에 모임이 닫힌다 */
	public boolean isEndableAt(LocalDateTime now) {
		return !now.isBefore(this.checkinEndAt);
	}

	/** 집합 시각이 이 시각이거나 더 이르면 자동 종료할 때가 된 모임이다. 내 모임의 '완료'도 같은 기준을 쓴다 */
	public static LocalDateTime autoEndCutoff(LocalDateTime now) {
		return now.minusHours(AUTO_END_HOURS);
	}

	/** 방장이 취소할 수 있는 모임인지. 집합 시각이 지났어도 되지만, 자동 종료할 때가 되면 작업이 돌기 전이어도 끝난 모임으로 본다 */
	public boolean isCancelableAt(LocalDateTime now) {
		return isActive() && this.meetAt.isAfter(autoEndCutoff(now));
	}

	/** 참가자 없는 모임을 방장이 취소한다. 취소할 수 있는지는 부르는 쪽이 먼저 확인한다 */
	public void cancelWithoutParticipants(LocalDateTime now) {
		this.status = MeetingStatus.CANCELED;
		this.canceledAt = now;
		this.cancelType = CancelType.NO_PARTICIPANTS;
	}

	/** 집합 시각이 됐는지. 이때부터는 참가자에게 취소 동의를 구할 수 없다 */
	public boolean hasStartedAt(LocalDateTime now) {
		return !now.isBefore(this.meetAt);
	}

	/** 방장 말고 승인된 사람이 있는지 (승인 인원은 방장을 포함한다) */
	public boolean hasApprovedParticipants() {
		return this.approvedCount > 1;
	}

	/** 승인된 참가자가 있으면 바꿀 수 없는 항목(설명·정원을 뺀 모두)이 하나라도 바뀌는지 */
	public boolean isChangedBeyondDescriptionAndCapacity(MeetingEdit edit) {
		boolean same = Objects.equals(this.place.getId(), edit.place().getId())
				&& Objects.equals(this.category.getId(), edit.category().getId()) && this.title.equals(edit.title())
				&& schedule().equals(edit.schedule()) && this.joinType == edit.joinType()
				&& condition().equals(edit.condition()) && Objects.equals(this.kakaoMapUrl, edit.kakaoMapUrl());

		return !same;
	}

	/** 이미 승인한 사람을 내보낼 수 없으므로 현재 인원(방장 포함) 밑으로는 못 줄인다. null은 제한 없음 */
	public boolean canChangeCapacityTo(Integer capacity) {
		return capacity == null || capacity >= this.approvedCount;
	}

	/**
	 * 모든 항목을 새 값으로 바꾼다. 정원과 현재 인원으로 모집중·마감을 다시 정하므로, 승인이 끼어들지 못하게 모임 행을 잠그고 읽은 뒤 부른다. 고쳐도
	 * 되는지는 부르는 쪽이 먼저 확인한다
	 */
	public void edit(MeetingEdit edit) {
		this.place = edit.place();
		this.category = edit.category();
		this.title = edit.title();
		this.description = edit.description();
		this.meetAt = edit.schedule().meetAt();
		this.cancelDeadlineAt = edit.schedule().cancelDeadlineAt();
		this.checkinStartAt = edit.schedule().checkinStartAt();
		this.checkinEndAt = edit.schedule().checkinEndAt();
		this.capacity = edit.capacity();
		this.joinType = edit.joinType();
		this.genderCondition = edit.condition().genderCondition();
		this.ageBands = edit.condition().ageBands();
		this.kakaoMapUrl = edit.kakaoMapUrl();
		this.status = isFull() ? MeetingStatus.FULL : MeetingStatus.RECRUITING;
	}

	/** 정원이 찼는지. 제한 없는 모임은 차지 않는다 */
	public boolean isFull() {
		return this.capacity != null && this.approvedCount >= this.capacity;
	}

	public MeetingSchedule schedule() {
		return new MeetingSchedule(this.meetAt, this.cancelDeadlineAt, this.checkinStartAt, this.checkinEndAt);
	}

	private ParticipationCondition condition() {
		return new ParticipationCondition(this.genderCondition, this.ageBands);
	}

}
