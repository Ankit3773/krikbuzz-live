package com.krikbuzz.ai;

import java.time.Duration;

/** Every kind of LLM call, with its time limit (whole call, failover included), temperature and output cap. */
public enum LlmJob {

	// Output caps include any "thinking" tokens on reasoning models (Gemini 3.x, gpt-oss), so even the
	// one-word moderation reply needs room; a cap that's too small comes back as empty content.
	COMMENTARY(Duration.ofSeconds(8), 0.2, 1500),
	MODERATION(Duration.ofMillis(2500), 0.0, 200),
	ASK(Duration.ofSeconds(8), 0.2, 500),
	SUMMARY(Duration.ofSeconds(10), 0.2, 800);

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
