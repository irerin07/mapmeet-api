package com.mapmeet.api.domain.meeting.repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Set;

import com.mapmeet.api.domain.meeting.domain.Attendance;
import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.meeting.domain.MyMeetingFilter;
import com.mapmeet.api.domain.meeting.domain.MyMeetingPhase;
import com.mapmeet.api.domain.meeting.domain.MyMeetingRow;
import com.mapmeet.api.domain.meeting.domain.Participation;
import com.mapmeet.api.domain.meeting.domain.ParticipationRole;
import com.mapmeet.api.domain.meeting.domain.ParticipationStatus;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.domain.place.domain.Place;
import com.mapmeet.api.global.paging.PagedResult;
import com.mapmeet.api.support.RepositoryTestSupport;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

/** 내 모임·지난 모임 목록. 진행중·모집중·완료·취소 구분은 쿼리에만 있어 경계값도 여기서 본다 */
class MyMeetingQueryTest extends RepositoryTestSupport {

	private static final MyMeetingFilter ALL = MyMeetingFilter.builder().build();

	@Autowired
	ParticipationRepository participationRepository;

	@Test
	void 개설한_모임과_승인되거나_승인_대기_중인_모임을_내_역할과_출석_결과를_붙여_준다() {
		Member me = fixtures.member();
		Meeting hosted = meetingAt(me, clock.now().plusDays(1));
		Meeting approved = meetingAt(fixtures.member(), clock.now().plusDays(2));
		Meeting requested = meetingAt(fixtures.member(), clock.now().plusDays(3));
		Participation participation = fixtures.approved(approved, me);
		fixtures.requested(requested, me);
		setParticipation(participation, "attendance = 'ATTENDED'");

		assertThat(this.participationRepository.findMyMeetings(me.getId(), clock.now(), ALL, 1, 20).items())
			.extracting(MyMeetingQueryTest::id, MyMeetingRow::role, MyMeetingRow::participationStatus,
					MyMeetingRow::attendance)
			.containsExactlyInAnyOrder(
					tuple(hosted.getId(), ParticipationRole.HOST, ParticipationStatus.APPROVED, null),
					tuple(approved.getId(), ParticipationRole.PARTICIPANT, ParticipationStatus.APPROVED,
							Attendance.ATTENDED),
					tuple(requested.getId(), ParticipationRole.PARTICIPANT, ParticipationStatus.REQUESTED, null));
	}

	@Test
	void 거절되거나_내가_취소한_신청과_남의_모임은_빠지고_취소_뒤_다시_신청한_모임은_한_번만_나온다() {
		Member me = fixtures.member();
		meetingAt(fixtures.member(), clock.now().plusDays(1));
		setParticipation(fixtures.requested(meetingAt(fixtures.member(), clock.now().plusDays(1)), me),
				"status = 'REJECTED'");
		setParticipation(fixtures.requested(meetingAt(fixtures.member(), clock.now().plusDays(1)), me),
				"status = 'CANCELED'");
		Meeting reapplied = meetingAt(fixtures.member(), clock.now().plusDays(1));
		setParticipation(fixtures.requested(reapplied, me), "status = 'CANCELED'");
		fixtures.requested(reapplied, me);

		assertThat(this.participationRepository.findMyMeetings(me.getId(), clock.now(), ALL, 1, 20).items())
			.extracting(MyMeetingQueryTest::id)
			.containsExactly(reapplied.getId());
	}

	/** 자동 거절 작업이 돌기 전이어도 거절된 신청과 똑같이 뺀다 (2026-12-27 결정). 승인된 참가와 방장은 마감 뒤에도 나온다 */
	@Test
	void 승인받지_못한_신청은_신청_마감_시각이_되면_내_모임에서_빠진다() {
		Member me = fixtures.member();
		LocalDateTime meetAtOfClosed = clock.now().plusHours(2);
		Meeting hosted = meetingAt(me, meetAtOfClosed);
		Meeting approved = meetingAt(fixtures.member(), meetAtOfClosed);
		fixtures.approved(approved, me);
		fixtures.requested(meetingAt(fixtures.member(), meetAtOfClosed), me);
		Meeting stillOpen = meetingAt(fixtures.member(), meetAtOfClosed.plusSeconds(1));
		fixtures.requested(stillOpen, me);

		assertThat(this.participationRepository.findMyMeetings(me.getId(), clock.now(), ALL, 1, 20).items())
			.extracting(MyMeetingQueryTest::id)
			.containsExactlyInAnyOrder(hosted.getId(), approved.getId(), stillOpen.getId());
	}

	/** 지도에서는 숨기지만, 이미 만든 모임은 장소가 숨겨져도 내 기록에서 사라지지 않는다 */
	@Test
	void 장소가_숨겨진_모임도_나온다() {
		Member me = fixtures.member();
		Meeting meeting = meetingAt(me, clock.now().plusDays(1));
		Place place = meeting.getPlace();
		em.createNativeQuery("update place set active = false where id = :id")
			.setParameter("id", place.getId())
			.executeUpdate();

		assertThat(this.participationRepository.findMyMeetings(me.getId(), clock.now(), ALL, 1, 20).items())
			.extracting(MyMeetingQueryTest::id, (row) -> row.meeting().getPlaceName())
			.containsExactly(tuple(meeting.getId(), place.getName()));
	}

	/** 진행중은 집합 시각부터, 완료는 집합 시각에서 정확히 48시간이 지났을 때부터. 자동 종료 작업이 상태를 바꾸기 전에도 완료로 본다 */
	@Test
	void 집합_시각_전은_모집중_집합_시각부터_48시간은_진행중_그_뒤는_완료다() {
		Member me = fixtures.member();
		Meeting beforeMeetAt = meetingAt(me, clock.now().plusMinutes(1));
		Meeting atMeetAt = meetingAt(me, clock.now());
		Meeting before48Hours = meetingAt(me, clock.now().minusHours(48).plusMinutes(1));
		Meeting at48Hours = meetingAt(me, clock.now().minusHours(48));

		assertThat(this.participationRepository.findMyMeetings(me.getId(), clock.now(), ALL, 1, 20).items())
			.extracting(MyMeetingQueryTest::id, MyMeetingRow::phase)
			.containsExactlyInAnyOrder(tuple(beforeMeetAt.getId(), MyMeetingPhase.UPCOMING),
					tuple(atMeetAt.getId(), MyMeetingPhase.ONGOING),
					tuple(before48Hours.getId(), MyMeetingPhase.ONGOING),
					tuple(at48Hours.getId(), MyMeetingPhase.COMPLETED));
	}

	@Test
	void 종료된_모임은_완료_취소된_모임은_취소이고_정원이_찬_모임은_모집중에_남는다() {
		Member me = fixtures.member();
		Meeting ended = meetingAt(me, clock.now().minusHours(1));
		end(ended);
		Meeting canceledBeforeMeetAt = meetingAt(me, clock.now().plusDays(1));
		cancel(canceledBeforeMeetAt);
		Meeting canceledLongAgo = meetingAt(me, clock.now().minusDays(10));
		cancel(canceledLongAgo);
		Meeting full = meetingAt(me, clock.now().plusDays(2));
		setMeeting(full, "status = 'FULL'");

		assertThat(this.participationRepository.findMyMeetings(me.getId(), clock.now(), ALL, 1, 20).items())
			.extracting(MyMeetingQueryTest::id, MyMeetingRow::phase)
			.containsExactlyInAnyOrder(tuple(ended.getId(), MyMeetingPhase.COMPLETED),
					tuple(canceledBeforeMeetAt.getId(), MyMeetingPhase.CANCELED),
					tuple(canceledLongAgo.getId(), MyMeetingPhase.CANCELED),
					tuple(full.getId(), MyMeetingPhase.UPCOMING));
	}

	@Test
	void 진행중_모집중_완료_취소_순이고_앞의_둘은_가까운_순_뒤의_둘은_최근_순이다() {
		Member me = fixtures.member();
		Meeting canceledOld = meetingAt(me, clock.now().minusDays(5));
		Meeting canceledRecent = meetingAt(me, clock.now().plusDays(5));
		cancel(canceledOld);
		cancel(canceledRecent);
		Meeting completedOld = meetingAt(me, clock.now().minusDays(9));
		Meeting completedRecent = meetingAt(me, clock.now().minusDays(3));
		Meeting upcomingFar = meetingAt(me, clock.now().plusDays(4));
		Meeting upcomingNear = meetingAt(me, clock.now().plusDays(1));
		Meeting ongoingLater = meetingAt(me, clock.now().minusHours(1));
		Meeting ongoingEarlier = meetingAt(me, clock.now().minusHours(5));

		assertThat(this.participationRepository.findMyMeetings(me.getId(), clock.now(), ALL, 1, 20).items())
			.extracting(MyMeetingQueryTest::id)
			.containsExactly(ongoingEarlier.getId(), ongoingLater.getId(), upcomingNear.getId(), upcomingFar.getId(),
					completedRecent.getId(), completedOld.getId(), canceledRecent.getId(), canceledOld.getId());
	}

	@Test
	void 집합_시각이_같으면_먼저_만든_모임부터_페이지로_나눠_준다() {
		Member me = fixtures.member();
		Meeting ongoing = meetingAt(me, clock.now().minusHours(1));
		Meeting first = meetingAt(me, clock.now().plusDays(1));
		Meeting second = meetingAt(fixtures.member(), clock.now().plusDays(1));
		fixtures.approved(second, me);

		PagedResult<MyMeetingRow> page1 = this.participationRepository.findMyMeetings(me.getId(), clock.now(), ALL, 1,
				2);
		PagedResult<MyMeetingRow> page2 = this.participationRepository.findMyMeetings(me.getId(), clock.now(), ALL, 2,
				2);

		assertThat(page1.items()).extracting(MyMeetingQueryTest::id).containsExactly(ongoing.getId(), first.getId());
		assertThat(page1.page().hasNext()).isTrue();
		assertThat(page2.items()).extracting(MyMeetingQueryTest::id).containsExactly(second.getId());
		assertThat(page2.page().hasNext()).isFalse();
	}

	@Test
	void 고른_단계의_모임만_준다() {
		Member me = fixtures.member();
		Meeting ongoing = meetingAt(me, clock.now().minusHours(1));
		meetingAt(me, clock.now().plusDays(1));
		meetingAt(me, clock.now().minusDays(3));
		Meeting canceled = meetingAt(me, clock.now().plusDays(2));
		cancel(canceled);
		MyMeetingFilter filter = MyMeetingFilter.builder()
			.phases(Set.of(MyMeetingPhase.ONGOING, MyMeetingPhase.CANCELED))
			.build();

		assertThat(this.participationRepository.findMyMeetings(me.getId(), clock.now(), filter, 1, 20).items())
			.extracting(MyMeetingQueryTest::id)
			.containsExactly(ongoing.getId(), canceled.getId());
	}

	@Test
	void 방장인_모임이나_참가한_모임만_고를_수_있다() {
		Member me = fixtures.member();
		Meeting hosted = meetingAt(me, clock.now().plusDays(1));
		Meeting joined = meetingAt(fixtures.member(), clock.now().plusDays(1));
		fixtures.approved(joined, me);
		MyMeetingFilter host = MyMeetingFilter.builder().role(ParticipationRole.HOST).build();
		MyMeetingFilter participant = MyMeetingFilter.builder().role(ParticipationRole.PARTICIPANT).build();

		assertThat(this.participationRepository.findMyMeetings(me.getId(), clock.now(), host, 1, 20).items())
			.extracting(MyMeetingQueryTest::id)
			.containsExactly(hosted.getId());
		assertThat(this.participationRepository.findMyMeetings(me.getId(), clock.now(), participant, 1, 20).items())
			.extracting(MyMeetingQueryTest::id)
			.containsExactly(joined.getId());
	}

	/** 날짜 경계는 전체 모임 목록과 같은 조건이라 MeetingFilterQueryTest가 맡는다 */
	@Test
	void 고른_카테고리와_기간의_모임만_준다() {
		Member me = fixtures.member();
		Meeting food = meetingAt(me, clock.now().plusDays(2));
		meetingAt(me, clock.now().plusDays(1));
		meetingAt(me, clock.now().plusDays(3));
		fixtures.meeting(me, (m) -> m.category(fixtures.category("TALK")));
		LocalDate day = food.getMeetAt().toLocalDate();
		MyMeetingFilter filter = MyMeetingFilter.builder()
			.categoryIds(Set.of(food.getCategory().getId()))
			.from(day)
			.to(day)
			.build();

		assertThat(this.participationRepository.findMyMeetings(me.getId(), clock.now(), filter, 1, 20).items())
			.extracting(MyMeetingQueryTest::id)
			.containsExactly(food.getId());
	}

	@Test
	void 지난_모임은_완료와_취소를_섞어_집합_시각이_최근인_순으로_페이지로_나눠_준다() {
		Member me = fixtures.member();
		meetingAt(me, clock.now().minusHours(1));
		meetingAt(me, clock.now().plusDays(1));
		Meeting completedOld = meetingAt(me, clock.now().minusDays(9));
		Meeting canceled = meetingAt(me, clock.now().minusDays(5));
		cancel(canceled);
		Meeting completedRecent = meetingAt(fixtures.member(), clock.now().minusDays(3));
		fixtures.approved(completedRecent, me);

		PagedResult<MyMeetingRow> page1 = this.participationRepository.findPastMeetings(me.getId(), clock.now(), ALL, 1,
				2);
		PagedResult<MyMeetingRow> page2 = this.participationRepository.findPastMeetings(me.getId(), clock.now(), ALL, 2,
				2);

		assertThat(page1.items()).extracting(MyMeetingQueryTest::id, MyMeetingRow::phase)
			.containsExactly(tuple(completedRecent.getId(), MyMeetingPhase.COMPLETED),
					tuple(canceled.getId(), MyMeetingPhase.CANCELED));
		assertThat(page1.page().hasNext()).isTrue();
		assertThat(page2.items()).extracting(MyMeetingQueryTest::id).containsExactly(completedOld.getId());
		assertThat(page2.page().hasNext()).isFalse();
	}

	@Test
	void 지난_모임에는_승인받지_못한_신청과_필터에_맞지_않는_모임이_빠진다() {
		Member me = fixtures.member();
		fixtures.requested(meetingAt(fixtures.member(), clock.now().minusDays(3)), me);
		setParticipation(fixtures.requested(meetingAt(fixtures.member(), clock.now().minusDays(3)), me),
				"status = 'CANCELED'");
		meetingAt(me, clock.now().minusDays(4));
		Meeting canceled = meetingAt(me, clock.now().minusDays(5));
		cancel(canceled);
		MyMeetingFilter filter = MyMeetingFilter.builder().phases(Set.of(MyMeetingPhase.CANCELED)).build();

		assertThat(this.participationRepository.findPastMeetings(me.getId(), clock.now(), ALL, 1, 20).items())
			.hasSize(2)
			.allMatch((row) -> row.role() == ParticipationRole.HOST);
		assertThat(this.participationRepository.findPastMeetings(me.getId(), clock.now(), filter, 1, 20).items())
			.extracting(MyMeetingQueryTest::id)
			.containsExactly(canceled.getId());
	}

	/** 모임을 취소하면서 방장의 참가 행까지 취소로 바꾸더라도 방장의 기록에서 사라지지 않는다 */
	@Test
	void 방장_참가_행이_취소되어도_개설한_모임은_두_목록에_나온다() {
		Member me = fixtures.member();
		Meeting canceled = meetingAt(me, clock.now().plusDays(1));
		cancel(canceled);
		em.createNativeQuery("update participation set status = 'CANCELED' where meeting_id = :id")
			.setParameter("id", canceled.getId())
			.executeUpdate();

		assertThat(this.participationRepository.findMyMeetings(me.getId(), clock.now(), ALL, 1, 20).items())
			.extracting(MyMeetingQueryTest::id)
			.containsExactly(canceled.getId());
		assertThat(this.participationRepository.findPastMeetings(me.getId(), clock.now(), ALL, 1, 20).items())
			.extracting(MyMeetingQueryTest::id)
			.containsExactly(canceled.getId());
	}

	@Test
	void 지난_모임도_집합_시각이_같으면_먼저_만든_모임부터_준다() {
		Member me = fixtures.member();
		Meeting first = meetingAt(fixtures.member(), clock.now().minusDays(3));
		Meeting second = meetingAt(me, clock.now().minusDays(3));
		fixtures.approved(first, me);

		assertThat(this.participationRepository.findPastMeetings(me.getId(), clock.now(), ALL, 1, 20).items())
			.extracting(MyMeetingQueryTest::id)
			.containsExactly(first.getId(), second.getId());
	}

	private static Long id(MyMeetingRow row) {
		return row.meeting().getMeeting().getId();
	}

	private Meeting meetingAt(Member host, LocalDateTime meetAt) {
		return fixtures.meeting(host,
				(m) -> m.meetAt(meetAt)
					.cancelDeadlineAt(meetAt.minusHours(2))
					.checkinStartAt(meetAt.minusMinutes(20))
					.checkinEndAt(meetAt.plusMinutes(40)));
	}

	/** 참가 취소·거절·출석 판정 기능이 아직 없어 SQL로 바꾼다 */
	private void setParticipation(Participation participation, String assignment) {
		em.flush();
		em.createNativeQuery("update participation set " + assignment + " where id = :id")
			.setParameter("id", participation.getId())
			.executeUpdate();
	}

	/** 모임 종료·취소 기능이 아직 없어 SQL로 바꾼다 */
	private void end(Meeting meeting) {
		setMeeting(meeting, "status = 'ENDED', ended_at = meet_at");
	}

	private void cancel(Meeting meeting) {
		setMeeting(meeting, "status = 'CANCELED', canceled_at = created_at, cancel_type = 'AGREED'");
	}

	private void setMeeting(Meeting meeting, String assignment) {
		em.flush();
		em.createNativeQuery("update meeting set " + assignment + " where id = :id")
			.setParameter("id", meeting.getId())
			.executeUpdate();
	}

}
