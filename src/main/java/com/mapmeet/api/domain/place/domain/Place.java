package com.mapmeet.api.domain.place.domain;

import com.mapmeet.api.global.common.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.locationtech.jts.geom.Point;

/**
 * 공공데이터에서 적재한 장소. (source, source_id)가 원본 레코드 하나다. 원본에서 사라지면 지우지 않고 active = false (모임이
 * 참조하므로).
 */
@Entity
@Table(name = "place")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Place extends BaseTimeEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, columnDefinition = "enum('SANGGA','PARK','STATION','MUSEUM','TOUR','ADDRESS')")
	private PlaceSource source;

	/** 원본 레코드 ID (상가업소번호 등) */
	@Column(name = "source_id", nullable = false, length = 50)
	private String sourceId;

	@Column(nullable = false, length = 200)
	private String name;

	/** 상가정보 업종 소분류 코드 */
	@Column(name = "industry_code", length = 20)
	private String industryCode;

	@Column(name = "industry_name", length = 100)
	private String industryName;

	@Column(name = "road_address", length = 300)
	private String roadAddress;

	@Column(name = "jibun_address", length = 300)
	private String jibunAddress;

	/** 시군구 코드 (법정동코드 앞 5자리). 지도 축소 시 시군구 묶음과 비회원 지역별 모임 수 집계용 */
	@Column(name = "district_code", length = 5, columnDefinition = "char(5)")
	private String districtCode;

	/** SRID 4326. JTS Point는 x = 경도, y = 위도 */
	@Column(nullable = false, columnDefinition = "point")
	private Point location;

	/** 적재 기준 (예: 202609) */
	@Column(name = "data_version", nullable = false, length = 20)
	private String dataVersion;

	@Column(nullable = false)
	private boolean active;

	@Builder
	private Place(PlaceSource source, String sourceId, String name, String industryCode, String industryName,
			String roadAddress, String jibunAddress, String districtCode, Point location, String dataVersion) {
		this.source = source;
		this.sourceId = sourceId;
		this.name = name;
		this.industryCode = industryCode;
		this.industryName = industryName;
		this.roadAddress = roadAddress;
		this.jibunAddress = jibunAddress;
		this.districtCode = districtCode;
		this.location = location;
		this.dataVersion = dataVersion;
		this.active = true;
	}

}
