package com.krikbuzz.auth;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.Optional;

import javax.crypto.SecretKey;

import org.springframework.stereotype.Service;

import com.krikbuzz.common.config.KrikbuzzProperties;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

/** Issues and checks HS256 JWTs: sub = user id, role claim, 12 h expiry. The secret comes from JWT_SECRET. */
@Service
public class JwtService {

	static final Duration LIFETIME = Duration.ofHours(12);

	private final SecretKey key;

	private final Clock clock;

	public JwtService(KrikbuzzProperties props, Clock clock) {
		String secret = props.jwt() == null ? null : props.jwt().secret();
		byte[] bytes = secret == null ? new byte[0] : secret.getBytes(StandardCharsets.UTF_8);
		if (bytes.length < 32) {
			// Fail at startup rather than run with a guessable signing key.
			throw new IllegalStateException("JWT_SECRET must be at least 32 bytes");
		}
		this.key = Keys.hmacShaKeyFor(bytes);
		this.clock = clock;
	}

	public String issue(User user) {
		Instant now = clock.instant();
		return Jwts.builder()
			.subject(String.valueOf(user.getId()))
			.claim("role", user.getRole())
			.issuedAt(Date.from(now))
			.expiration(Date.from(now.plus(LIFETIME)))
			.signWith(key, Jwts.SIG.HS256)
			.compact();
	}

	/** The caller if the token is genuine, unexpired and well-formed; empty otherwise. */
	public Optional<AuthUser> verify(String token) {
		try {
			Claims claims = Jwts.parser()
				.verifyWith(key)
				.clock(() -> Date.from(clock.instant()))
				.build()
				.parseSignedClaims(token)
				.getPayload();
			String role = claims.get("role", String.class);
			if (!"FAN".equals(role) && !"ADMIN".equals(role)) {
				return Optional.empty();
			}
			return Optional.of(new AuthUser(Long.parseLong(claims.getSubject()), role));
		}
		catch (JwtException | IllegalArgumentException e) {
			return Optional.empty();
		}
	}

}
