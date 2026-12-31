package com.mapmeet.api.domain.meeting.api;

import java.time.LocalDateTime;
import java.util.Set;

import com.mapmeet.api.domain.meeting.application.MeetingCreateCommand;
import com.mapmeet.api.domain.meeting.application.MeetingEditCommand;
import com.mapmeet.api.domain.meeting.domain.AgeBand;
import com.mapmeet.api.domain.meeting.domain.GenderCondition;
import com.mapmeet.api.domain.meeting.domain.JoinType;
import com.mapmeet.api.domain.meeting.domain.MeetingSchedule;
import com.mapmeet.api.domain.meeting.domain.ParticipationCondition;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** 모임 개설 요청. 수정도 같은 칸을 같은 규칙으로 모두 받으므로 함께 쓴다 */
public record MeetingCreateRequest(@NotNull Long placeId, @NotNull Long categoryId,
		@NotBlank @Size(max = 30, message = "제목은 30자까지 입력해 주세요.") String title,
		@NotBlank @Size(max = 2000, message = "설명은 2000자까지 입력해 주세요.") String description,
		@NotNull @OnTenMinuteMark(message = "집합 시각은 10분 단위로 정해 주세요.") @OnSupportedDate(
				message = "집합 날짜를 확인해 주세요. 오늘부터 2개월 뒤 날짜까지 정할 수 있습니다.") LocalDateTime meetAt,
		@Min(value = 2, message = CAPACITY_MESSAGE) @Max(value = 999, message = CAPACITY_MESSAGE) Integer capacity,
		@NotNull JoinType joinType, @NotNull GenderCondition genderCondition, Set<AgeBand> ageBands,
		@NotNull(message = DEADLINE_MESSAGE) @Min(value = 1, message = DEADLINE_MESSAGE) @Max(value = 24,
				message = DEADLINE_MESSAGE) Integer deadlineHoursBefore,
		@NotNull(message = CHECKIN_START_MESSAGE) @Min(value = 0, message = CHECKIN_START_MESSAGE) @Max(value = 60,
				message = CHECKIN_START_MESSAGE) @TenMinuteMultiple(
						message = CHECKIN_START_MESSAGE) Integer checkinStartMinutesBefore,
		@NotNull(message = CHECKIN_END_MESSAGE) @Min(value = 10, message = CHECKIN_END_MESSAGE) @Max(value = 60,
				message = CHECKIN_END_MESSAGE) @TenMinuteMultiple(
						message = CHECKIN_END_MESSAGE) Integer checkinEndMinutesAfter,
		@Size(max = 500, message = KAKAO_MAP_MESSAGE) @Pattern(
				regexp = "^https://(place\\.map\\.kakao\\.com|kko\\.to)/\\S+$",
				message = KAKAO_MAP_MESSAGE) String kakaoMapUrl) {

	MeetingCreateCommand toCommand(long hostId, String createRequestKey) {
		return new MeetingCreateCommand(hostId, this.placeId, this.categoryId, this.title, this.description,
				this.meetAt, this.capacity, this.joinType,
				new ParticipationCondition(this.genderCondition, this.ageBands == null ? Set.of() : this.ageBands),
				this.deadlineHoursBefore, this.checkinStartMinutesBefore, this.checkinEndMinutesAfter, this.kakaoMapUrl,
				createRequestKey);
	}

	MeetingEditCommand toEditCommand(long memberId, long meetingId) {
		return new MeetingEditCommand(memberId, meetingId, this.placeId, this.categoryId, this.title, this.description,
				MeetingSchedule.of(this.meetAt, this.deadlineHoursBefore, this.checkinStartMinutesBefore,
						this.checkinEndMinutesAfter),
				this.capacity, this.joinType,
				new ParticipationCondition(this.genderCondition, this.ageBands == null ? Set.of() : this.ageBands),
				this.kakaoMapUrl);
	}

	private static final String CAPACITY_MESSAGE = "정원은 방장을 포함해 2~999명으로 정하거나 비워 두세요(제한 없음).";

	private static final String DEADLINE_MESSAGE = "신청 마감은 집합 1~24시간 전 중에서 정해 주세요.";

	private static final String KAKAO_MAP_MESSAGE = "카카오맵에서 복사한 장소 링크를 붙여 넣어 주세요.";

	private static final String CHECKIN_START_MESSAGE = "체크인 시작은 집합 0~60분 전 중에서 10분 단위로 정해 주세요.";

	private static final String CHECKIN_END_MESSAGE = "체크인 끝은 집합 10~60분 뒤 중에서 10분 단위로 정해 주세요.";

}
