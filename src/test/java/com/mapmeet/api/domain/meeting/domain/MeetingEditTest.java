package com.mapmeet.api.domain.meeting.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Stream;

import com.mapmeet.api.domain.category.domain.Category;
import com.mapmeet.api.domain.place.domain.Place;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import org.springframework.beans.BeanUtils;
import org.springframework.test.util.ReflectionTestUtils;

/** 모임 수정 규칙. 집합 시각 전까지 고칠 수 있고, 승인된 참가자가 있으면 설명과 정원만 바꿀 수 있다 */
class MeetingEditTest {

	private static final LocalDateTime MEET_AT = LocalDateTime.of(2027, 1, 10, 19, 0);

	@ParameterizedTest
	@EnumSource(value = MeetingStatus.class, names = { "RECRUITING", "FULL" })
	void 모집중이거나_마감된_모임은_집합_시각_1분_전까지_수정할_수_있다(MeetingStatus status) {
		Meeting meeting = meeting(status);

		assertThat(meeting.isEditableAt(MEET_AT.minusMinutes(1))).isTrue();
	}

	@Test
	void 집합_시각이_되면_수정할_수_없다() {
		Meeting meeting = meeting(MeetingStatus.RECRUITING);

		assertThat(meeting.isEditableAt(MEET_AT)).isFalse();
	}

	@ParameterizedTest
	@EnumSource(value = MeetingStatus.class, names = { "ENDED", "CANCELED" })
	void 종료되거나_취소된_모임은_집합_시각_전이어도_수정할_수_없다(MeetingStatus status) {
		Meeting meeting = meeting(status);

		assertThat(meeting.isEditableAt(MEET_AT.minusDays(1))).isFalse();
	}

	@Test
	void 설명과_정원만_바꾸면_다른_항목은_그대로다() {
		Meeting meeting = meeting(MeetingStatus.RECRUITING);
		MeetingEditDraft draft = new MeetingEditDraft(meeting);
		draft.description = "2층에서 만나요";
		draft.capacity = null;

		assertThat(meeting.isChangedBeyondDescriptionAndCapacity(draft.build())).isFalse();
	}

	@ParameterizedTest
	@MethodSource("lockedChanges")
	void 설명과_정원이_아닌_항목이_하나라도_바뀌면_알아낸다(String item, Consumer<MeetingEditDraft> change) {
		Meeting meeting = meeting(MeetingStatus.RECRUITING);
		MeetingEditDraft draft = new MeetingEditDraft(meeting);
		change.accept(draft);

		assertThat(meeting.isChangedBeyondDescriptionAndCapacity(draft.build())).as(item).isTrue();
	}

	static Stream<Arguments> lockedChanges() {
		return Stream.of(change("장소", (draft) -> draft.place = place(2L)),
				change("카테고리", (draft) -> draft.category = category(2L)),
				change("제목", (draft) -> draft.title = "점심 모임"),
				change("집합 시각", (draft) -> draft.meetAt = MEET_AT.plusMinutes(10)),
				change("신청 마감", (draft) -> draft.deadlineHoursBefore = 3),
				change("체크인 시작", (draft) -> draft.checkinStartMinutesBefore = 30),
				change("체크인 끝", (draft) -> draft.checkinEndMinutesAfter = 30),
				change("참가 방식", (draft) -> draft.joinType = JoinType.INSTANT),
				change("성별 조건", (draft) -> draft.genderCondition = GenderCondition.MALE),
				change("연령대 조건", (draft) -> draft.ageBands = Set.of(AgeBand.THIRTIES)),
				change("카카오맵 링크", (draft) -> draft.kakaoMapUrl = "https://kko.to/abc"));
	}

	@ParameterizedTest
	@NullSource
	@ValueSource(ints = { 3, 4 })
	void 정원은_현재_인원과_같거나_많게_또는_제한_없음으로_바꿀_수_있다(Integer capacity) {
		Meeting meeting = meetingWithApproved(3);

		assertThat(meeting.canChangeCapacityTo(capacity)).isTrue();
	}

	@Test
	void 정원을_현재_인원보다_적게_줄일_수_없다() {
		Meeting meeting = meetingWithApproved(3);

		assertThat(meeting.canChangeCapacityTo(2)).isFalse();
	}

	@Test
	void 수정하면_모든_항목이_새_값이_된다() {
		Meeting meeting = meeting(MeetingStatus.RECRUITING);
		MeetingEditDraft draft = new MeetingEditDraft(meeting);
		draft.place = place(2L);
		draft.category = category(2L);
		draft.title = "점심 모임";
		draft.description = "2층에서 만나요";
		draft.meetAt = MEET_AT.plusDays(1);
		draft.deadlineHoursBefore = 3;
		draft.checkinStartMinutesBefore = 30;
		draft.checkinEndMinutesAfter = 10;
		draft.capacity = 6;
		draft.joinType = JoinType.INSTANT;
		draft.genderCondition = GenderCondition.MALE;
		draft.ageBands = Set.of(AgeBand.THIRTIES);
		draft.kakaoMapUrl = "https://kko.to/abc";
		MeetingEdit edit = draft.build();

		meeting.edit(edit);

		assertThat(meeting.isChangedBeyondDescriptionAndCapacity(edit)).isFalse();
		assertThat(meeting.getDescription()).isEqualTo("2층에서 만나요");
		assertThat(meeting.getCapacity()).isEqualTo(6);
	}

	@ParameterizedTest
	@CsvSource({ "3, FULL", "4, RECRUITING", ", RECRUITING" })
	void 마감된_모임의_정원을_늘리거나_제한을_없애면_다시_모집중이_된다(Integer capacity, MeetingStatus expected) {
		Meeting meeting = meetingWithApproved(3);
		ReflectionTestUtils.setField(meeting, "status", MeetingStatus.FULL);

		meeting.edit(withCapacity(meeting, capacity));

		assertThat(meeting.getStatus()).isEqualTo(expected);
	}

	@Test
	void 모집중인_모임의_정원을_현재_인원까지_줄이면_마감된다() {
		Meeting meeting = meetingWithApproved(3);

		meeting.edit(withCapacity(meeting, 3));

		assertThat(meeting.getStatus()).isEqualTo(MeetingStatus.FULL);
	}

	private static MeetingEdit withCapacity(Meeting meeting, Integer capacity) {
		MeetingEditDraft draft = new MeetingEditDraft(meeting);
		draft.capacity = capacity;
		return draft.build();
	}

	private static Arguments change(String item, Consumer<MeetingEditDraft> change) {
		return Arguments.of(item, change);
	}

	private static Place place(long id) {
		Place place = Place.builder().name("장소 " + id).build();
		ReflectionTestUtils.setField(place, "id", id);
		return place;
	}

	private static Category category(long id) {
		Category category = BeanUtils.instantiateClass(Category.class);
		ReflectionTestUtils.setField(category, "id", id);
		return category;
	}

	/** 승인 인원은 방장을 포함한다. 엔티티로는 올릴 수 없어(조건부 UPDATE) 직접 넣는다 */
	private static Meeting meetingWithApproved(int approvedCount) {
		Meeting meeting = meeting(MeetingStatus.RECRUITING);
		ReflectionTestUtils.setField(meeting, "approvedCount", approvedCount);
		return meeting;
	}

	private static Meeting meeting(MeetingStatus status) {
		Meeting meeting = Meeting.builder()
			.place(place(1L))
			.category(category(1L))
			.title("저녁 모임")
			.description("같이 저녁 먹어요")
			.meetAt(MEET_AT)
			.capacity(4)
			.cancelDeadlineAt(MEET_AT.minusHours(2))
			.checkinStartAt(MEET_AT.minusMinutes(20))
			.checkinEndAt(MEET_AT.plusMinutes(40))
			.build();
		// 종료·취소는 아직 만들지 않은 기능이라 상태를 직접 넣는다
		ReflectionTestUtils.setField(meeting, "status", status);
		return meeting;
	}

}
