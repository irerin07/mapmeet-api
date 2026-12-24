package com.mapmeet.api.domain.meeting.repository;

import java.time.LocalDateTime;
import java.util.List;

import com.mapmeet.api.domain.category.domain.QCategory;
import com.mapmeet.api.domain.meeting.domain.DistrictCategoryCount;
import com.mapmeet.api.domain.meeting.domain.DistrictCategoryCountRow;
import com.mapmeet.api.domain.meeting.domain.MeetingFilter;
import com.mapmeet.api.domain.meeting.domain.MeetingListRow;
import com.mapmeet.api.domain.meeting.domain.PlaceMeetingRow;
import com.mapmeet.api.domain.meeting.domain.PlacePinRow;
import com.mapmeet.api.domain.meeting.domain.ProvincePinRow;
import com.mapmeet.api.domain.meeting.domain.QMeeting;
import com.mapmeet.api.domain.meeting.domain.RegionPinRow;
import com.mapmeet.api.domain.place.domain.MapArea;
import com.mapmeet.api.domain.place.domain.PlaceExpressions;
import com.mapmeet.api.domain.place.domain.QDistrict;
import com.mapmeet.api.domain.place.domain.QPlace;
import com.mapmeet.api.domain.place.domain.QProvince;
import com.mapmeet.api.global.paging.PagedResult;
import com.mapmeet.api.global.paging.Paging;
import com.querydsl.core.types.Expression;
import com.querydsl.core.types.Projections;
import com.querydsl.core.types.dsl.Expressions;
import com.querydsl.core.types.dsl.NumberExpression;
import com.querydsl.core.types.dsl.NumberPath;
import com.querydsl.jpa.JPAExpressions;
import com.querydsl.jpa.impl.JPAQueryFactory;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
class MeetingMapRepositoryImpl implements MeetingMapRepository {

	private static final QMeeting MEETING = QMeeting.meeting;

	private static final QPlace PLACE = QPlace.place;

	private static final QDistrict DISTRICT = QDistrict.district;

	private static final QProvince PROVINCE = QProvince.province;

	private static final QCategory CATEGORY = QCategory.category;

	private final JPAQueryFactory queryFactory;

	@Override
	public List<PlacePinRow> findPlacePins(MapArea area, LocalDateTime now, MeetingFilter filter) {
		return this.queryFactory
			.select(Projections.constructor(PlacePinRow.class, PLACE.id, PLACE.name, PlaceExpressions.latitude(PLACE),
					PlaceExpressions.longitude(PLACE), MEETING.count()))
			.from(MEETING)
			.join(MEETING.place, PLACE)
			.where(PlaceExpressions.within(PLACE, area), PlaceExpressions.active(PLACE),
					MeetingConditions.visible(MEETING, now, filter))
			.groupBy(PLACE.id)
			.fetch();
	}

	@Override
	public List<RegionPinRow> findRegionPins(LocalDateTime now, MeetingFilter filter) {
		QPlace averaged = new QPlace("averagedPlace");

		return this.queryFactory
			.select(Projections.constructor(RegionPinRow.class, DISTRICT.code, DISTRICT.provinceName, DISTRICT.name,
					positionOr(DISTRICT.latitude,
							averageOfPlaces(averaged, PlaceExpressions.averageLatitude(averaged), now, filter)),
					positionOr(DISTRICT.longitude,
							averageOfPlaces(averaged, PlaceExpressions.averageLongitude(averaged), now, filter)),
					MEETING.count()))
			.from(MEETING)
			.join(MEETING.place, PLACE)
			.join(DISTRICT)
			.on(DISTRICT.code.eq(PLACE.districtCode))
			.where(PlaceExpressions.active(PLACE), MeetingConditions.visible(MEETING, now, filter))
			.groupBy(DISTRICT.code)
			.fetch();
	}

	private static NumberExpression<Double> positionOr(NumberPath<Double> position, Expression<Double> fallback) {
		return Expressions.numberTemplate(Double.class, "coalesce({0}, {1})", position, fallback);
	}

	/** 바깥 쿼리의 시군구에서 보이는 모임이 있는 장소들의 평균. 모임이 여럿인 장소도 한 번만 넣는다 */
	private static Expression<Double> averageOfPlaces(QPlace place, NumberExpression<Double> average, LocalDateTime now,
			MeetingFilter filter) {
		QMeeting meeting = new QMeeting("averagedMeeting");

		return JPAExpressions.select(average)
			.from(place)
			.where(place.districtCode.eq(DISTRICT.code), PlaceExpressions.active(place),
					JPAExpressions.selectOne()
						.from(meeting)
						.where(meeting.place.eq(place), MeetingConditions.visible(meeting, now, filter))
						.exists());
	}

	@Override
	public List<ProvincePinRow> findProvincePins(LocalDateTime now, MeetingFilter filter) {
		return this.queryFactory
			.select(Projections.constructor(ProvincePinRow.class, PROVINCE.code, PROVINCE.name, PROVINCE.shortName,
					PROVINCE.latitude, PROVINCE.longitude, MEETING.count()))
			.from(MEETING)
			.join(MEETING.place, PLACE)
			.join(DISTRICT)
			.on(DISTRICT.code.eq(PLACE.districtCode))
			.join(PROVINCE)
			.on(PROVINCE.code.eq(DISTRICT.code.substring(0, 2)))
			.where(PlaceExpressions.active(PLACE), MeetingConditions.visible(MEETING, now, filter))
			.groupBy(PROVINCE.code)
			.fetch();
	}

	@Override
	public List<DistrictCategoryCountRow> countByDistrictAndCategory(LocalDateTime now, boolean applicableOnly) {
		MeetingFilter filter = MeetingFilter.viewing(applicableOnly);

		return List.copyOf(this.queryFactory
			.select(Projections.constructor(DistrictCategoryCount.class, DISTRICT.code, DISTRICT.provinceName,
					DISTRICT.name, CATEGORY.code, CATEGORY.name, MEETING.count()))
			.from(MEETING)
			.join(MEETING.place, PLACE)
			.join(DISTRICT)
			.on(DISTRICT.code.eq(PLACE.districtCode))
			.join(MEETING.category, CATEGORY)
			.where(PlaceExpressions.active(PLACE), MeetingConditions.visible(MEETING, now, filter))
			.groupBy(DISTRICT.code, CATEGORY.id)
			.orderBy(DISTRICT.code.asc(), CATEGORY.sortOrder.asc(), CATEGORY.id.asc())
			.fetch());
	}

	@Override
	public PagedResult<PlaceMeetingRow> findPlaceMeetings(long placeId, LocalDateTime now, MeetingFilter filter,
			int page, int size) {
		List<PlaceMeetingRow> rows = this.queryFactory.select(placeMeetingRow())
			.from(MEETING)
			.join(MEETING.category, CATEGORY)
			.where(MEETING.place.id.eq(placeId), MeetingConditions.visible(MEETING, now, filter))
			.orderBy(MEETING.meetAt.asc(), MEETING.id.asc())
			.offset(Paging.offset(page, size))
			.limit(Paging.fetchSize(size))
			.fetch();

		return PagedResult.fromFetched(rows, page, size);
	}

	@Override
	public PagedResult<MeetingListRow> findMeetings(LocalDateTime now, MeetingFilter filter, int page, int size) {
		List<MeetingListRow> rows = this.queryFactory
			.select(Projections.constructor(MeetingListRow.class, placeMeetingRow(), PLACE.id, PLACE.name,
					DISTRICT.provinceName, DISTRICT.name))
			.from(MEETING)
			.join(MEETING.place, PLACE)
			.join(MEETING.category, CATEGORY)
			.leftJoin(DISTRICT)
			.on(DISTRICT.code.eq(PLACE.districtCode))
			.where(PlaceExpressions.active(PLACE), MeetingConditions.visible(MEETING, now, filter))
			.orderBy(MEETING.meetAt.asc(), MEETING.id.asc())
			.offset(Paging.offset(page, size))
			.limit(Paging.fetchSize(size))
			.fetch();

		return PagedResult.fromFetched(rows, page, size);
	}

	private static Expression<PlaceMeetingRow> placeMeetingRow() {
		return Projections.constructor(PlaceMeetingRow.class, MEETING.id, MEETING.title, CATEGORY.code, CATEGORY.name,
				MEETING.meetAt, MEETING.capacity, MEETING.approvedCount, MEETING.status, MEETING.cancelDeadlineAt);
	}

}
