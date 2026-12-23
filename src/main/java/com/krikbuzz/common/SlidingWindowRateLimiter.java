package com.krikbuzz.common;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * At most N events per key in any window of the given length, kept in memory (one server, so that's enough).
 * Each key keeps the times of its last N allowed events; an event is allowed if the oldest of them has left the window.
 */
public class SlidingWindowRateLimiter {

	public record Decision(boolean allowed, long retryAfterSeconds) {
	}

	private final Clock clock;

	private final int max;

	private final Duration window;

	private final Map<String, Deque<Instant>> events = new ConcurrentHashMap<>();

	private final AtomicLong calls = new AtomicLong();

	public SlidingWindowRateLimiter(Clock clock, int max, Duration window) {
		this.clock = clock;
		this.max = max;
		this.window = window;
	}

	public Decision tryAcquire(String key) {
		Instant now = clock.instant();
		if (calls.incrementAndGet() % 1000 == 0) {
			forgetIdleKeys(now);
		}
		Deque<Instant> times = events.computeIfAbsent(key, (k) -> new ArrayDeque<>());
		synchronized (times) {
			while (!times.isEmpty() && !times.peekFirst().isAfter(now.minus(window))) {
				times.pollFirst();
			}
			if (times.size() < max) {
				times.addLast(now);
				return new Decision(true, 0);
			}
			Duration wait = Duration.between(now, times.peekFirst().plus(window));
			long seconds = Math.max(1, (wait.toMillis() + 999) / 1000);
			return new Decision(false, seconds);
		}
	}

	/** Keys with no event inside the window are dropped, so memory doesn't grow with every user or IP ever seen. */
	private void forgetIdleKeys(Instant now) {
		events.entrySet().removeIf((e) -> {
			synchronized (e.getValue()) {
				Instant last = e.getValue().peekLast();
				return last == null || !last.isAfter(now.minus(window));
			}
		});
	}

	int trackedKeys() {
		return events.size();
	}

}
