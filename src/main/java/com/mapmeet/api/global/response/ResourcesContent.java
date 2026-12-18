package com.mapmeet.api.global.response;

import java.util.List;

/** 목록 응답의 content. {"resources": [...]} */
public record ResourcesContent<T>(List<T> resources) {
}
