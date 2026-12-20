package com.mapmeet.api.domain.meeting.api;

import java.time.LocalDateTime;
import java.util.Set;

import com.mapmeet.api.domain.meeting.domain.AgeBand;
import com.mapmeet.api.domain.meeting.domain.GenderCondition;
import com.mapmeet.api.domain.meeting.domain.JoinType;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** 모임 개설 요청 */
public record MeetingCreateRequest(@NotNull Long placeId, @NotNull Long categoryId,
		@NotBlank @Size(max = 30, message = "제목은 30자까지 입력해 주세요.") String title,
		@NotBlank @Size(max = 2000, message = "설명은 2000자까지 입력해 주세요.") String description, @NotNull LocalDateTime meetAt,
		@Min(value = 2, message = CAPACITY_MESSAGE) @Max(value = 999, message = CAPACITY_MESSAGE) Integer capacity,
		@NotNull JoinType joinType, @NotNull GenderCondition genderCondition, Set<AgeBand> ageBands,
		@NotNull(message = DEADLINE_MESSAGE) @Min(value = 1, message = DEADLINE_MESSAGE) @Max(value = 24,
				message = DEADLINE_MESSAGE) Integer deadlineHoursBefore,
		Integer checkinStartMinutesBefore, Integer checkinEndMinutesAfter, String kakaoMapUrl) {

	private static final String CAPACITY_MESSAGE = "정원은 방장을 포함해 2~999명으로 정하거나 비워 두세요(제한 없음).";

	private static final String DEADLINE_MESSAGE = "신청 마감은 집합 1~24시간 전 중에서 정해 주세요.";

}
