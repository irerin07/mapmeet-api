package com.mapmeet.api.domain.place.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Immutable;

/**
 * 시군구. 값은 마이그레이션으로만 바뀌어 앱은 읽기만 한다. 장소의 시군구 코드에는 폐지된 옛 코드가 있을 수 있어 {@link Place}와 연관관계로 잇지
 * 않고 쿼리에서 코드로 잇는다
 */
@Entity
@Immutable
@Table(name = "district")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class District {

	/** 법정동코드 앞 5자리. 앞 2자리가 시도 코드다 */
	@Id
	@Column(length = 5, columnDefinition = "char(5)")
	private String code;

	@Column(name = "province_name", nullable = false, length = 20)
	private String provinceName;

	/** 시도를 뺀 이름 (예: 종로구, 수원시 장안구) */
	@Column(nullable = false, length = 50)
	private String name;

	/** 대표 위치. 경계 자료가 아직 없는 새 구는 null */
	private Double latitude;

	private Double longitude;

}
