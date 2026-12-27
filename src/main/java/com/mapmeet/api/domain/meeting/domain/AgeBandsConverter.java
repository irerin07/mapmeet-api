package com.mapmeet.api.domain.meeting.domain;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.Set;
import java.util.stream.Collectors;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

/** meeting.age_bands (MySQL SET) ↔ Set&lt;AgeBand&gt;. 비어 있으면 NULL = 연령 무관 */
@Converter
public class AgeBandsConverter implements AttributeConverter<Set<AgeBand>, String> {

	@Override
	public String convertToDatabaseColumn(Set<AgeBand> bands) {
		if (bands == null || bands.isEmpty()) {
			return null;
		}
		return bands.stream().sorted().map(AgeBand::code).collect(Collectors.joining(","));
	}

	@Override
	public Set<AgeBand> convertToEntityAttribute(String value) {
		if (value == null || value.isBlank()) {
			return EnumSet.noneOf(AgeBand.class);
		}
		return Arrays.stream(value.split(","))
			.map(AgeBand::fromCode)
			.collect(Collectors.toCollection(() -> EnumSet.noneOf(AgeBand.class)));
	}

}
