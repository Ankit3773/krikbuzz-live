package com.krikbuzz.ai;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.Map;

/**
 * Calls per model per day, counted the way Gemini counts its free-tier quota: the day resets at midnight
 * Pacific time. Out of budget means "skip this model", so we fail over before Google starts returning 429s.
 */
public class DailyBudget {

	private static final ZoneId QUOTA_ZONE = ZoneId.of("America/Los_Angeles");

	private final Clock clock;

	private final int limitPerModel;

	private final Map<String, LocalDate> day = new HashMap<>();

	private final Map<String, Integer> used = new HashMap<>();

	public DailyBudget(Clock clock, int limitPerModel) {
		this.clock = clock;
		this.limitPerModel = limitPerModel;
	}

	/** Takes one call from today's budget for this model; false if today's budget is used up. */
	public boolean tryAcquire(String model) {
		return tryAcquire(model, 1);
	}

	/** The same, but false once this share of the budget (0 to 1) is used, whoever used it. */
	public synchronized boolean tryAcquire(String model, double share) {
		LocalDate today = LocalDate.now(clock.withZone(QUOTA_ZONE));
		if (!today.equals(day.get(model))) {
			day.put(model, today);
			used.put(model, 0);
		}
		int count = used.get(model);
		if (count >= limitPerModel * share) {
			return false;
		}
		used.put(model, count + 1);
		return true;
	}

}
