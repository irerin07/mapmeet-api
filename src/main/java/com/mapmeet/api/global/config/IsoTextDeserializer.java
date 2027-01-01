package com.mapmeet.api.global.config;

import java.time.DateTimeException;
import java.util.function.Function;

import tools.jackson.core.JsonParser;
import tools.jackson.core.JsonToken;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.deser.std.StdScalarDeserializer;

/**
 * 날짜·시각을 ISO 형식의 문자열로만 읽는다. Jackson의 기본 구현은 숫자와 배열도 받고, 끝의 Z(UTC)나 초의 소수점 아래를 버린다. 배열은 끄는
 * 설정이 없다
 */
class IsoTextDeserializer<T> extends StdScalarDeserializer<T> {

	private final Function<String, T> parser;

	IsoTextDeserializer(Class<T> type, Function<String, T> parser) {
		super(type);
		this.parser = parser;
	}

	@Override
	@SuppressWarnings("unchecked")
	public T deserialize(JsonParser json, DeserializationContext context) {
		if (!json.hasToken(JsonToken.VALUE_STRING)) {
			return (T) context.handleUnexpectedToken(getValueType(context), json);
		}

		String text = json.getString();
		try {
			return this.parser.apply(text.trim());
		}
		catch (DateTimeException ex) {
			return (T) context.handleWeirdStringValue(handledType(), text, "ISO 형식의 날짜·시각이 아님");
		}
	}

}
