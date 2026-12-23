package com.krikbuzz.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;

import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;

import com.krikbuzz.support.LiveMatchTestBase;

/** Password guessing is slowed down: a few attempts per minute per IP, then 429 with Retry-After. */
@TestPropertySource(properties = "krikbuzz.auth.attempts-per-minute=3")
class AuthRateLimitTest extends LiveMatchTestBase {

	@Test
	void fourthAttemptInAMinuteIs429() throws Exception {
		String wrong = "{\"email\":\"fan@krikbuzz.test\",\"password\":\"guess-123\"}";
		for (int i = 0; i < 3; i++) {
			assertThat(post("/api/auth/login", wrong, null).statusCode()).isEqualTo(401);
		}
		HttpResponse<String> fourth = post("/api/auth/login", wrong, null);

		assertThat(fourth.statusCode()).isEqualTo(429);
		assertThat(fourth.headers().firstValue("Retry-After")).isPresent();
		assertThat(fourth.body()).contains("Too many login or signup attempts");
	}

}
