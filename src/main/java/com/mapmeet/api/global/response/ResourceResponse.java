package com.mapmeet.api.global.response;

/** 단건 성공 응답. {"content": {"resource": {...}}} */
public record ResourceResponse<T>(ResourceContent<T> content) {

	public static <T> ResourceResponse<T> of(T resource) {
		return new ResourceResponse<>(new ResourceContent<>(resource));
	}

}
