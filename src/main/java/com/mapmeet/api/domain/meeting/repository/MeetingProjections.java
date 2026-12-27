package com.mapmeet.api.domain.meeting.repository;

import com.mapmeet.api.domain.category.domain.QCategory;
import com.mapmeet.api.domain.meeting.domain.MeetingListRow;
import com.mapmeet.api.domain.meeting.domain.PlaceMeetingRow;
import com.mapmeet.api.domain.meeting.domain.QMeeting;
import com.mapmeet.api.domain.place.domain.QDistrict;
import com.mapmeet.api.domain.place.domain.QPlace;
import com.querydsl.core.types.Expression;
import com.querydsl.core.types.Projections;

/** 모임 목록 쿼리가 함께 쓰는 조회 결과 모양. 쿼리는 여기서 읽는 표를 조인해 두어야 한다 */
final class MeetingProjections {

	private MeetingProjections() {
	}

	static Expression<PlaceMeetingRow> placeMeetingRow(QMeeting meeting, QCategory category) {
		return Projections.constructor(PlaceMeetingRow.class, meeting.id, meeting.title, category.code, category.name,
				meeting.meetAt, meeting.capacity, meeting.approvedCount, meeting.status, meeting.cancelDeadlineAt);
	}

	static Expression<MeetingListRow> meetingListRow(QMeeting meeting, QCategory category, QPlace place,
			QDistrict district) {
		return Projections.constructor(MeetingListRow.class, placeMeetingRow(meeting, category), place.id, place.name,
				district.provinceName, district.name);
	}

}
