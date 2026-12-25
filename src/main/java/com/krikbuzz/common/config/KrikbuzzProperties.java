package com.krikbuzz.common.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Typed app settings under the "krikbuzz" prefix in application.yaml.
 * Values come from the YAML files and, for secrets, from environment variables.
 */
@ConfigurationProperties(prefix = "krikbuzz")
public record KrikbuzzProperties(Jwt jwt, Simulator simulator, Hub hub, Ai ai) {

	/** JWT signing secret, read from JWT_SECRET. Validated when auth is added on Day 3. */
	public record Jwt(String secret) {
	}

	/** Whether the ball simulator runs, and the gap between balls in milliseconds. */
	public record Simulator(boolean enabled, long intervalMs) {
	}

	/** How many recent balls each match hub keeps in memory for fast replay. */
	public record Hub(int ringSize) {
	}

	/** LLM providers. Keys and model IDs come only from environment variables; blank means "not configured". */
	public record Ai(Gemini gemini, Groq groq) {

		/** Gemini's OpenAI-compatible endpoint. The general model serves Ask and chat; both names may be the same model. */
		public record Gemini(String baseUrl, String apiKey, String commentaryModel, String generalModel,
				String reasoningEffort, int dailyBudget, int commentaryDailyBudget) {
		}

		/** Fallback provider, used when Gemini fails, times out or is over budget. */
		public record Groq(String baseUrl, String apiKey, String model, String reasoningEffort) {
		}

	}

}
