package com.mapmeet.api.domain.common;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;

import lombok.Getter;

import org.hibernate.annotations.CreationTimestamp;

/** created_at만 있는 테이블의 공통 컬럼. 시각은 애플리케이션(KST)이 넣는다 */
@Getter
@MappedSuperclass
public abstract class BaseCreatedEntity {

	@CreationTimestamp
	@Column(name = "created_at", nullable = false, updatable = false)
	private LocalDateTime createdAt;

}
