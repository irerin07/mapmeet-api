package com.mapmeet.api.global.config;

import tools.jackson.core.JsonParser;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.deser.jdk.StringDeserializer;

import org.springframework.boot.jackson.JacksonComponent;

/**
 * 짝이 깨진 이모지가 든 문자열을 거절한다. 이모지 하나는 UTF-16 값 두 개(서로게이트 쌍)인데, 하나만 있으면 UTF-8로 바꿀 수 없어 DB에
 * '?'로 저장된다. JSON 문법은 이런 값을 허용하므로(RFC 8259 8.2절) 읽을 때 직접 확인한다
 */
@JacksonComponent
public class WellFormedStringDeserializer extends StringDeserializer {

	@Override
	public String deserialize(JsonParser parser, DeserializationContext context) {
		String value = super.deserialize(parser, context);
		if (value != null && hasUnpairedSurrogate(value)) {
			return context.reportInputMismatch(this, "짝이 깨진 서로게이트가 있는 문자열");
		}

		return value;
	}

	/** codePoints()는 짝이 맞는 둘을 글자 하나로 합치므로, 남은 서로게이트는 모두 짝이 없는 것이다 */
	private static boolean hasUnpairedSurrogate(String value) {
		return value.codePoints().anyMatch((codePoint) -> Character.getType(codePoint) == Character.SURROGATE);
	}

}
