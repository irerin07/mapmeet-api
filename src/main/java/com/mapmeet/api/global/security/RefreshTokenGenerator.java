package com.mapmeet.api.global.security;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

import org.springframework.stereotype.Component;

/**
 * 리프레시 토큰 원문 생성과 해시. 원문은 JWT가 아닌 무작위 256비트(Base64 URL 43자)이고, DB에는 SHA-256 해시(64자 16진수)만
 * 저장한다.
 */
@Component
public class RefreshTokenGenerator {

	private static final int TOKEN_BYTES = 32;

	private final SecureRandom random = new SecureRandom();

	public String generate() {
		byte[] bytes = new byte[TOKEN_BYTES];
		this.random.nextBytes(bytes);

		return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
	}

	public String hash(String token) {
		try {
			byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));

			return HexFormat.of().formatHex(digest);
		}
		catch (NoSuchAlgorithmException ex) {
			throw new IllegalStateException("SHA-256 해시 실패", ex);
		}
	}

}
