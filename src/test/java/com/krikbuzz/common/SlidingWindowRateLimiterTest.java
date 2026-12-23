package com.krikbuzz.common;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.api.Test;

import com.krikbuzz.support.MutableClock;

class SlidingWindowRateLimiterTest {

	private final MutableClock clock = new MutableClock(Instant.parse("2026-12-24T10:00:00Z"));

	private final SlidingWindowRateLimiter limiter = new SlidingWindowRateLimiter(clock, 5, Duration.ofSeconds(10));

	@Test
	void sixthEventInTheWindowIsRefusedWithTheWaitInSeconds() {
		for (int i = 0; i < 5; i++) {
			assertThat(limiter.tryAcquire("u1").allowed()).isTrue();
		}
		SlidingWindowRateLimiter.Decision sixth = limiter.tryAcquire("u1");

		assertThat(sixth.allowed()).isFalse();
		assertThat(sixth.retryAfterSeconds()).isEqualTo(10);
	}

	@Test
	void theWindowSlidesSoTheWaitShrinks() {
		for (int i = 0; i < 5; i++) {
			assertThat(limiter.tryAcquire("u1").allowed()).isTrue();
			clock.advance(Duration.ofSeconds(2)); // events at 0, 2, 4, 6, 8 s
		}
		// now 10 s: the event at 0 s has left the window
		assertThat(limiter.tryAcquire("u1").allowed()).isTrue();
		clock.advance(Duration.ofMillis(500));
		SlidingWindowRateLimiter.Decision d = limiter.tryAcquire("u1");
		assertThat(d.allowed()).isFalse();
		assertThat(d.retryAfterSeconds()).isEqualTo(2); // the 2 s event leaves at 12 s; now is 10.5 s → round up
	}

	@Test
	void idleKeysAreForgottenSoMemoryDoesNotGrowForever() {
		for (int i = 0; i < 5; i++) {
			limiter.tryAcquire("old-" + i);
		}
		clock.advance(Duration.ofSeconds(11)); // all 5 are now outside the window

		for (int i = 0; i < 1000; i++) { // the cleanup runs every 1000 calls
			limiter.tryAcquire("busy");
		}

		assertThat(limiter.trackedKeys()).isEqualTo(1);
	}

	@Test
	void keysAreIndependent() {
		for (int i = 0; i < 5; i++) {
			limiter.tryAcquire("u1");
		}
		assertThat(limiter.tryAcquire("u2").allowed()).isTrue();
	}

}
