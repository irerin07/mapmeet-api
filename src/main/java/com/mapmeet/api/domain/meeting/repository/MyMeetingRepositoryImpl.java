package com.mapmeet.api.domain.meeting.repository;

import java.time.LocalDateTime;
import java.util.List;

import com.mapmeet.api.domain.category.domain.QCategory;
import com.mapmeet.api.domain.meeting.domain.MyMeetingFilter;
import com.mapmeet.api.domain.meeting.domain.MyMeetingRow;
import com.mapmeet.api.domain.meeting.domain.ParticipationRole;
import com.mapmeet.api.domain.meeting.domain.ParticipationStatus;
import com.mapmeet.api.domain.meeting.domain.QMeeting;
import com.mapmeet.api.domain.meeting.domain.QParticipation;
import com.mapmeet.api.domain.place.domain.QDistrict;
import com.mapmeet.api.domain.place.domain.QPlace;
import com.mapmeet.api.global.paging.PagedResult;
import com.mapmeet.api.global.paging.Paging;
import com.querydsl.core.types.Projections;
import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.jpa.impl.JPAQuery;
import com.querydsl.jpa.impl.JPAQueryFactory;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
class MyMeetingRepositoryImpl implements MyMeetingRepository {

	private static final QParticipation PARTICIPATION = QParticipation.participation;

	private static final QMeeting MEETING = QMeeting.meeting;

	private static final QPlace PLACE = QPlace.place;

	private static final QDistrict DISTRICT = QDistrict.district;

	private static final QCategory CATEGORY = QCategory.category;

	private final JPAQueryFactory queryFactory;

	@Override
	public PagedResult<MyMeetingRow> findMyMeetings(long memberId, LocalDateTime now, MyMeetingFilter filter, int page,
			int size) {
		List<MyMeetingRow> rows = meetingsOf(memberId, now, filter, page, size)
			.where(hostedOr(PARTICIPATION.status.eq(ParticipationStatus.APPROVED).or(waitingAt(now))))
			.orderBy(MyMeetingConditions.phaseThenDate(MEETING, now))
			.fetch();

		return PagedResult.fromFetched(rows, page, size);
	}

	@Override
	public PagedResult<MyMeetingRow> findPastMeetings(long memberId, LocalDateTime now, MyMeetingFilter filter,
			int page, int size) {
		List<MyMeetingRow> rows = meetingsOf(memberId, now, filter, page, size)
			.where(hostedOr(PARTICIPATION.status.eq(ParticipationStatus.APPROVED)),
					MyMeetingConditions.over(MEETING, now))
			.orderBy(MEETING.meetAt.desc(), MEETING.id.asc())
			.fetch();

		return PagedResult.fromFetched(rows, page, size);
	}

	/** 이 회원의 참가 행과 이어진 모임 중 필터에 맞는 것. 어떤 신청 상태까지 넣을지와 순서는 목록마다 정한다 */
	private JPAQuery<MyMeetingRow> meetingsOf(long memberId, LocalDateTime now, MyMeetingFilter filter, int page,
			int size) {
		return this.queryFactory
			.select(Projections.constructor(MyMeetingRow.class,
					MeetingProjections.meetingListRow(MEETING, CATEGORY, PLACE, DISTRICT),
					MyMeetingConditions.phaseOrder(MEETING, now), PARTICIPATION.role, PARTICIPATION.status,
					PARTICIPATION.attendance))
			.from(PARTICIPATION)
			.join(PARTICIPATION.meeting, MEETING)
			.join(MEETING.place, PLACE)
			.join(MEETING.category, CATEGORY)
			.leftJoin(DISTRICT)
			.on(DISTRICT.code.eq(PLACE.districtCode))
			.where(PARTICIPATION.member.id.eq(memberId),
					MyMeetingConditions.matches(PARTICIPATION, MEETING, now, filter))
			.offset(Paging.offset(page, size))
			.limit(Paging.fetchSize(size));
	}

	/** 아직 승인을 기다리는 신청. 신청 마감 시각이 되면 자동 거절 작업이 돌기 전이어도 거절된 것으로 본다 */
	private static BooleanExpression waitingAt(LocalDateTime now) {
		return PARTICIPATION.status.eq(ParticipationStatus.REQUESTED).and(MEETING.cancelDeadlineAt.gt(now));
	}

	/** 개설한 모임은 방장 참가 행의 상태와 상관없이 넣는다 */
	private static BooleanExpression hostedOr(BooleanExpression joined) {
		return PARTICIPATION.role.eq(ParticipationRole.HOST).or(joined);
	}

}
