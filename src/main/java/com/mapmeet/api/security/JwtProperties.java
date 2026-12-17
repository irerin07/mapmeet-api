package com.mapmeet.api.security;

import java.time.Duration;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * JWT 설정. secret은 Base64로 인코딩한 256비트 이상 값이어야 한다 (환경 변수 JWT_SECRET).
 */
@Validated
@ConfigurationProperties(prefix = "jwt")
public record JwtProperties(
		@NotBlank String secret,
		@NotBlank String issuer,
		@NotNull Duration accessTokenTtl,
		@NotNull Duration refreshTokenTtl) {
}
