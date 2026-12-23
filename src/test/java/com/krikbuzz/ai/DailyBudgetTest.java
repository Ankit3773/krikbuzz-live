package com.krikbuzz.ai;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.api.Test;

import com.krikbuzz.support.MutableClock;

class DailyBudgetTest {

	@Test
	void eachModelHasItsOwnLimit() {
		DailyBudget budget = new DailyBudget(new MutableClock(Instant.parse("2026-12-24T10:00:00Z")), 2);

		assertThat(budget.tryAcquire("a")).isTrue();
		assertThat(budget.tryAcquire("a")).isTrue();
		assertThat(budget.tryAcquire("a")).isFalse();
		assertThat(budget.tryAcquire("b")).isTrue();
	}

	@Test
	void resetsAtMidnightPacificNotMidnightUtcOrIndia() {
		// 23:59 in Los Angeles (UTC-8 in December) = 07:59 UTC = 13:29 in India.
		MutableClock clock = new MutableClock(Instant.parse("2026-12-24T07:59:00Z"));
		DailyBudget budget = new DailyBudget(clock, 1);
		assertThat(budget.tryAcquire("a")).isTrue();
		assertThat(budget.tryAcquire("a")).isFalse();

		clock.advance(Duration.ofMinutes(2)); // 00:01 next day in Los Angeles

		assertThat(budget.tryAcquire("a")).isTrue();
	}

}
