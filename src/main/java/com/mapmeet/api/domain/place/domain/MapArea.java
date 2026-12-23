package com.mapmeet.api.domain.place.domain;

import java.math.BigDecimal;

/** 지도 화면에 보이는 영역. 남서쪽(sw)과 북동쪽(ne) 꼭짓점의 위도·경도 */
public record MapArea(double swLat, double swLng, double neLat, double neLng) {

	/** 장소별 핀을 주는 영역의 최대 폭(위도·경도 각각, 도). 서울시 크기 정도. 더 넓으면 화면이 시군구 묶음을 쓴다 */
	static final BigDecimal MAX_PLACE_PIN_SPAN = new BigDecimal("0.3");

	/** 다각형으로 찾는 영역의 최대 폭(위도·경도 각각, 도). 우리나라 전체가 들어가는 크기. 더 넓으면 거의 모든 장소를 보므로 인덱스가 소용없다 */
	private static final BigDecimal MAX_POLYGON_SPAN = BigDecimal.TEN;

	/**
	 * 장소별 핀을 줄 수 있을 만큼 좁은 영역인지. double 뺄셈은 37.85 - 37.55 = 0.30000000000000426처럼 오차가 생기므로
	 * 입력한 십진수 그대로 뺀다
	 */
	public boolean fitsPlacePins() {
		return fits(MAX_PLACE_PIN_SPAN);
	}

	/**
	 * 다각형으로 바꿔 SPATIAL 인덱스로 찾을 수 있는 폭인지. 4326 다각형의 변은 지구 곡면을 따라 휘어서, 세계만큼 넓은 영역은 다각형이 뜻한
	 * 네모와 전혀 다른 모양이 된다
	 */
	public boolean fitsPolygon() {
		return fits(MAX_POLYGON_SPAN);
	}

	private boolean fits(BigDecimal maxSpan) {
		return span(this.swLat, this.neLat).compareTo(maxSpan) <= 0
				&& span(this.swLng, this.neLng).compareTo(maxSpan) <= 0;
	}

	/** SRID 4326 다각형 WKT. 4326은 위도·경도 순서다 */
	public String toPolygonWkt() {
		return "POLYGON((%s %s, %s %s, %s %s, %s %s, %s %s))".formatted(this.swLat, this.swLng, this.neLat, this.swLng,
				this.neLat, this.neLng, this.swLat, this.neLng, this.swLat, this.swLng);
	}

	/** 영역 한가운데 점의 WKT (SRID 4326, 위도·경도 순서) */
	public String toCenterWkt() {
		return "POINT(%s %s)".formatted((this.swLat + this.neLat) / 2, (this.swLng + this.neLng) / 2);
	}

	private static BigDecimal span(double from, double to) {
		return BigDecimal.valueOf(to).subtract(BigDecimal.valueOf(from));
	}

}
