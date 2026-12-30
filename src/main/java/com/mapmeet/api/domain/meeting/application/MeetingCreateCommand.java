package com.mapmeet.api.domain.meeting.application;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.mapmeet.api.domain.meeting.domain.AgeBand;
import com.mapmeet.api.domain.meeting.domain.JoinType;
import com.mapmeet.api.domain.meeting.domain.ParticipationCondition;

/**
 * 모임 개설 입력. 시각은 방장이 입력한 간격(신청 마감 N시간 전, 체크인 N분 전·뒤) 그대로 받는다. 정원이 null이면 제한 없음.
 * createRequestKey는 소문자로 맞춘 멱등키(UUID)
 */
public record MeetingCreateCommand(long hostId, long placeId, long categoryId, String title, String description,
		LocalDateTime meetAt, Integer capacity, JoinType joinType, ParticipationCondition condition,
		int deadlineHoursBefore, int checkinStartMinutesBefore, int checkinEndMinutesAfter, String kakaoMapUrl,
		String createRequestKey) {

	/**
	 * 방장이 입력한 내용의 SHA-256(16진수 64자). 같은 멱등키로 다시 온 요청이 처음과 같은 내용인지 가린다. 입력 칸을 더하면 여기에도 넣는다
	 */
	public String contentHash() {
		// 연령대는 고른 순서가 달라도 같은 조건이다
		List<AgeBand> ageBands = this.condition.ageBands().stream().sorted().toList();

		String content = Stream
			.of(this.placeId, this.categoryId, this.title, this.description, this.meetAt, this.capacity, this.joinType,
					this.condition.genderCondition(), ageBands, this.deadlineHoursBefore,
					this.checkinStartMinutesBefore, this.checkinEndMinutesAfter, this.kakaoMapUrl)
			.map(MeetingCreateCommand::withLength)
			.collect(Collectors.joining());

		return sha256(content);
	}

	/** 길이를 앞에 붙여, 이어 붙였을 때 앞 칸의 끝과 뒤 칸의 처음이 섞이지 않게 한다 */
	private static String withLength(Object value) {
		String text = String.valueOf(value);

		return text.length() + ":" + text;
	}

	private static String sha256(String content) {
		try {
			byte[] digest = MessageDigest.getInstance("SHA-256").digest(content.getBytes(StandardCharsets.UTF_8));

			return HexFormat.of().formatHex(digest);
		}
		catch (NoSuchAlgorithmException ex) {
			throw new IllegalStateException("SHA-256을 쓸 수 없습니다", ex);
		}
	}

}
