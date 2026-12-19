package com.mapmeet.api.global.security;

import java.time.Clock;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Optional;
import javax.crypto.SecretKey;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Component;

/**
 * 액세스 토큰 발급과 검증. 리프레시 토큰은 JWT가 아니라 무작위 값이며 {@link RefreshTokenGenerator}가 만들고 해시만
 * refresh_token 테이블에 저장한다.
 */
@Component
public class JwtTokenProvider {

	private static final String ROLE_CLAIM = "role";

	private final JwtProperties properties;

	private final SecretKey key;

	private final Clock clock;

	public JwtTokenProvider(JwtProperties properties, Clock clock) {
		this.properties = properties;
		this.clock = clock;
		this.key = Keys.hmacShaKeyFor(Decoders.BASE64.decode(properties.secret()));
	}

	public String createAccessToken(long memberId, String role) {
		Instant now = clock.instant();
		return Jwts.builder()
			.issuer(properties.issuer())
			.subject(Long.toString(memberId))
			.claim(ROLE_CLAIM, role)
			.issuedAt(Date.from(now))
			.expiration(Date.from(now.plus(properties.accessTokenTtl())))
			.signWith(key)
			.compact();
	}

	/** 서명·만료·발급자를 검증하고 인증 객체를 만든다. 잘못된 토큰이면 비어 있다. */
	public Optional<Authentication> authenticate(String token) {
		try {
			Claims claims = Jwts.parser()
				.verifyWith(key)
				.requireIssuer(properties.issuer())
				.clock(() -> Date.from(clock.instant()))
				.build()
				.parseSignedClaims(token)
				.getPayload();
			Long memberId = Long.valueOf(claims.getSubject());
			String role = claims.get(ROLE_CLAIM, String.class);
			var authorities = List.of(new SimpleGrantedAuthority("ROLE_" + role));
			return Optional.of(new UsernamePasswordAuthenticationToken(memberId, null, authorities));
		}
		catch (JwtException | IllegalArgumentException ex) {
			return Optional.empty();
		}
	}

}
