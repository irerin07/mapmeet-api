package com.mapmeet.api.domain.place.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Immutable;

/** 시도. 값은 마이그레이션으로만 바뀌어 앱은 읽기만 한다 */
@Entity
@Immutable
@Table(name = "province")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Province {

	/** 시군구 코드 앞 2자리 */
	@Id
	@Column(length = 2, columnDefinition = "char(2)")
	private String code;

	@Column(nullable = false, length = 20)
	private String name;

	/** 지도 이름표에 쓰는 짧은 이름 (예: 서울) */
	@Column(name = "short_name", nullable = false, length = 10)
	private String shortName;

	/** 대표 위치 */
	@Column(nullable = false)
	private Double latitude;

	@Column(nullable = false)
	private Double longitude;

}
