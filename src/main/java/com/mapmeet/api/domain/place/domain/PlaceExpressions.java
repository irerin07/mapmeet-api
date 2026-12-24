package com.mapmeet.api.domain.place.domain;

import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.core.types.dsl.Expressions;
import com.querydsl.core.types.dsl.NumberExpression;

/** 장소를 함께 읽는 Querydsl 쿼리에 끼우는 조건과 값. 다른 도메인의 쿼리가 장소의 판단을 다시 쓰지 않게 여기에 둔다 */
public final class PlaceExpressions {

	private static final String LATITUDE = "function('ST_Latitude' as Double, {0})";

	private static final String LONGITUDE = "function('ST_Longitude' as Double, {0})";

	private PlaceExpressions() {
	}

	/** 쓸 수 있는 장소. 원본에서 사라져 숨긴 장소는 빠진다 */
	public static BooleanExpression active(QPlace place) {
		return place.active.isTrue();
	}

	/**
	 * 영역 안의 장소. SPATIAL 인덱스를 타려면 함수에 {@code as Boolean}이 있어야 한다. 빼고 {@code isTrue()}로
	 * 비교하면 Hibernate가 {@code MBRContains(...) = 1}로 내보내 인덱스를 타지 못한다
	 * (PlaceWithinIndexTest)
	 */
	public static BooleanExpression within(QPlace place, MapArea area) {
		return Expressions.booleanTemplate(
				"function('MBRContains' as Boolean, function('ST_GeomFromText', {0}, 4326), {1})", area.toPolygonWkt(),
				place.location);
	}

	/** MySQL이 126.98000000000002처럼 오차를 붙여 돌려주므로 소수 7자리(약 1cm)로 반올림한다 */
	public static NumberExpression<Double> latitude(QPlace place) {
		return Expressions.numberTemplate(Double.class, "round(" + LATITUDE + ", 7)", place.location);
	}

	public static NumberExpression<Double> longitude(QPlace place) {
		return Expressions.numberTemplate(Double.class, "round(" + LONGITUDE + ", 7)", place.location);
	}

	public static NumberExpression<Double> averageLatitude(QPlace place) {
		return Expressions.numberTemplate(Double.class, "round(avg(" + LATITUDE + "), 7)", place.location);
	}

	public static NumberExpression<Double> averageLongitude(QPlace place) {
		return Expressions.numberTemplate(Double.class, "round(avg(" + LONGITUDE + "), 7)", place.location);
	}

}
