package com.mapmeet.api.domain.place.api;

import com.mapmeet.api.domain.place.domain.MapArea;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

/** 지도 화면에 보이는 영역. 남서쪽(sw)과 북동쪽(ne) 꼭짓점의 위도·경도 */
public record MapAreaRequest(
		@NotNull(message = LATITUDE_MESSAGE) @DecimalMin(value = "-90",
				message = LATITUDE_MESSAGE) @DecimalMax(value = "90", message = LATITUDE_MESSAGE) Double swLat,
		@NotNull(message = LONGITUDE_MESSAGE) @DecimalMin(value = "-180",
				message = LONGITUDE_MESSAGE) @DecimalMax(value = "180", message = LONGITUDE_MESSAGE) Double swLng,
		@NotNull(message = LATITUDE_MESSAGE) @DecimalMin(value = "-90",
				message = LATITUDE_MESSAGE) @DecimalMax(value = "90", message = LATITUDE_MESSAGE) Double neLat,
		@NotNull(message = LONGITUDE_MESSAGE) @DecimalMin(value = "-180",
				message = LONGITUDE_MESSAGE) @DecimalMax(value = "180", message = LONGITUDE_MESSAGE) Double neLng) {

	static final String LATITUDE_MESSAGE = "위도는 -90부터 90까지 입력해 주세요.";

	static final String LONGITUDE_MESSAGE = "경도는 -180부터 180까지 입력해 주세요.";

	/** 모임 지도 컨트롤러도 같은 영역 입력을 받아서 public으로 둔다 */
	public MapArea toMapArea() {
		return new MapArea(this.swLat, this.swLng, this.neLat, this.neLng);
	}

	/** 남서쪽 꼭짓점이 북동쪽보다 위도·경도 모두 작아야 한다. 값이 빠졌으면 각 필드 검사가 알린다 */
	@AssertTrue(message = "지도 영역의 남서쪽 좌표가 북동쪽 좌표보다 작아야 합니다.")
	boolean isArea() {
		if (this.swLat == null || this.swLng == null || this.neLat == null || this.neLng == null) {
			return true;
		}

		return this.swLat < this.neLat && this.swLng < this.neLng;
	}

}
