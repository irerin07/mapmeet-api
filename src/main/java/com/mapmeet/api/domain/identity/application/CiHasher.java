package com.mapmeet.api.domain.identity.application;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * CI를 HMAC-SHA256으로 해시한다 (64자 16진수). 원문 CI는 저장하지 않는다. 비밀키가 바뀌면 기존 회원·재가입 제한과 비교할 수 없으므로
 * 운영 중에는 바꾸지 않는다.
 */
@Component
public class CiHasher {

	private static final String ALGORITHM = "HmacSHA256";

	private final SecretKeySpec key;

	public CiHasher(@Value("${mapmeet.identity.ci-hash-secret}") String secret) {
		this.key = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), ALGORITHM);
	}

	public String hash(String ci) {
		try {
			Mac mac = Mac.getInstance(ALGORITHM);
			mac.init(this.key);

			return HexFormat.of().formatHex(mac.doFinal(ci.getBytes(StandardCharsets.UTF_8)));
		}
		catch (GeneralSecurityException ex) {
			throw new IllegalStateException("CI 해시 실패", ex);
		}
	}

}
