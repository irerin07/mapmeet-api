package com.mapmeet.api.global.response;

/** 단건 응답의 content. {"resource": {...}} */
public record ResourceContent<T>(T resource) {
}
