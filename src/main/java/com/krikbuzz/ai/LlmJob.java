package com.krikbuzz.ai;

import java.time.Duration;

/** Every kind of LLM call, with its time limit (whole call, failover included), temperature and output cap. */
public enum LlmJob {

	COMMENTARY(Duration.ofSeconds(8), 0.2, 600),
	MODERATION(Duration.ofMillis(2500), 0.0, 5),
	ASK(Duration.ofSeconds(8), 0.2, 150),
	SUMMARY(Duration.ofSeconds(10), 0.2, 300);

	private final Duration timeout;

	private final double temperature;

	private final int maxTokens;

	LlmJob(Duration timeout, double temperature, int maxTokens) {
		this.timeout = timeout;
		this.temperature = temperature;
		this.maxTokens = maxTokens;
	}

	public Duration timeout() { return timeout; }
	public double temperature() { return temperature; }
	public int maxTokens() { return maxTokens; }

}
