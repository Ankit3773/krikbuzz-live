package com.krikbuzz.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;

import com.krikbuzz.common.config.KrikbuzzProperties;

/** Token rules without Spring: valid, expired, tampered, wrong key, short secret. */
class JwtServiceTest {

	private static final String SECRET = "unit-test-secret-that-is-long-enough-123";

	private static JwtService at(Instant now, String secret) {
		return new JwtService(new KrikbuzzProperties(new KrikbuzzProperties.Jwt(secret), null, null, null),
				Clock.fixed(now, ZoneOffset.UTC));
	}

	private static User fan() {
		User u = new User("a@b.com", "hash", "A", "FAN", Instant.EPOCH);
		try {
			var id = User.class.getDeclaredField("id");
			id.setAccessible(true);
			id.set(u, 42L);
		}
		catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
		return u;
	}

	@Test
	void validTokenGivesUserIdAndRole() {
		Instant now = Instant.parse("2026-12-24T10:00:00Z");
		String token = at(now, SECRET).issue(fan());

		assertThat(at(now.plusSeconds(60), SECRET).verify(token)).contains(new AuthUser(42, "FAN"));
	}

	@Test
	void expiredAfterTwelveHours() {
		Instant now = Instant.parse("2026-12-24T10:00:00Z");
		String token = at(now, SECRET).issue(fan());

		assertThat(at(now.plus(JwtService.LIFETIME).plusSeconds(1), SECRET).verify(token)).isEmpty();
	}

	@Test
	void tamperedOrForeignTokenIsRejected() {
		Instant now = Instant.parse("2026-12-24T10:00:00Z");
		String token = at(now, SECRET).issue(fan());
		String tampered = token.substring(0, token.length() - 2) + (token.endsWith("AA") ? "BB" : "AA");

		assertThat(at(now, SECRET).verify(tampered)).isEmpty();
		assertThat(at(now, "another-secret-that-is-also-long-enough!").verify(token)).isEmpty();
		assertThat(at(now, SECRET).verify("garbage")).isEmpty();
	}

	@Test
	void secretShorterThan32BytesFailsAtStartup() {
		assertThatThrownBy(() -> at(Instant.EPOCH, "too-short")).isInstanceOf(IllegalStateException.class);
	}

}
