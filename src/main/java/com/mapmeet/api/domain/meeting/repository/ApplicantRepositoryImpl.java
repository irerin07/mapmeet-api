package com.mapmeet.api.domain.meeting.repository;

import java.util.List;

import com.mapmeet.api.domain.meeting.domain.ApplicantRow;
import com.mapmeet.api.domain.meeting.domain.ParticipationStatus;
import com.mapmeet.api.domain.meeting.domain.QParticipation;
import com.mapmeet.api.domain.member.domain.QMember;
import com.mapmeet.api.global.paging.PagedResult;
import com.mapmeet.api.global.paging.Paging;
import com.querydsl.core.types.Projections;
import com.querydsl.jpa.impl.JPAQueryFactory;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
class ApplicantRepositoryImpl implements ApplicantRepository {

	private static final QParticipation PARTICIPATION = QParticipation.participation;

	private static final QMember MEMBER = QMember.member;

	private final JPAQueryFactory queryFactory;

	/** 신청 시각은 초 단위라 같을 수 있어, 신청할 때마다 커지는 ID로 순서를 정한다 */
	@Override
	public PagedResult<ApplicantRow> findApplicants(long meetingId, int page, int size) {
		List<ApplicantRow> rows = this.queryFactory
			.select(Projections.constructor(ApplicantRow.class, PARTICIPATION.id, MEMBER.id, MEMBER.nickname,
					MEMBER.role, MEMBER.profileImageUrl, MEMBER.bio, PARTICIPATION.requestedAt))
			.from(PARTICIPATION)
			.join(PARTICIPATION.member, MEMBER)
			.where(PARTICIPATION.meeting.id.eq(meetingId), PARTICIPATION.status.eq(ParticipationStatus.REQUESTED))
			.orderBy(PARTICIPATION.id.asc())
			.offset(Paging.offset(page, size))
			.limit(Paging.fetchSize(size))
			.fetch();

		return PagedResult.fromFetched(rows, page, size);
	}

}
