package com.krikbuzz.ai;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import tools.jackson.databind.json.JsonMapper;

/**
 * One provider speaking the OpenAI chat-completions format (Gemini's OpenAI endpoint, Groq).
 * Throws LlmCallException on anything unusable so the failover client can try the next provider.
 */
public class OpenAiCompatibleClient {

	@JsonIgnoreProperties(ignoreUnknown = true)
	record ChatResponse(List<Choice> choices) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	record Choice(Message message) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	record Message(String content) {
	}

	public static class LlmCallException extends Exception {

		public LlmCallException(String message) {
			super(message);
		}

	}

	private final String name;

	private final String baseUrl;

	private final String apiKey;

	private final String reasoningEffort;

	private final JsonMapper json;

	private final HttpClient http;

	public OpenAiCompatibleClient(String name, String baseUrl, String apiKey, String reasoningEffort, JsonMapper json) {
		this.name = name;
		this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
		this.apiKey = apiKey;
		this.reasoningEffort = (reasoningEffort == null || reasoningEffort.isBlank()) ? null : reasoningEffort;
		this.json = json;
		this.http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
	}

	public String name() {
		return name;
	}

	public String complete(String model, LlmJob job, String system, String user, Duration timeout)
			throws LlmCallException {
		Map<String, Object> body = new LinkedHashMap<>();
		body.put("model", model);
		body.put("messages", List.of(Map.of("role", "system", "content", system), Map.of("role", "user", "content", user)));
		body.put("temperature", job.temperature());
		body.put("max_tokens", job.maxTokens());
		if (reasoningEffort != null) {
			body.put("reasoning_effort", reasoningEffort);
		}
		HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + "/chat/completions"))
			.header("Content-Type", "application/json")
			.header("Authorization", "Bearer " + apiKey)
			.POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body)))
			.build();
		// The limit covers the whole answer. HttpRequest.timeout() alone stops counting once the headers arrive.
		CompletableFuture<HttpResponse<String>> call = http.sendAsync(request, HttpResponse.BodyHandlers.ofString());
		HttpResponse<String> response;
		try {
			response = call.get(timeout.toMillis(), TimeUnit.MILLISECONDS);
		}
		catch (TimeoutException e) {
			call.cancel(true);
			throw new LlmCallException("timeout");
		}
		catch (ExecutionException e) {
			throw new LlmCallException(e.getCause() instanceof HttpTimeoutException ? "timeout"
					: "io: " + e.getCause().getClass().getSimpleName());
		}
		catch (InterruptedException e) {
			call.cancel(true);
			Thread.currentThread().interrupt();
			throw new LlmCallException("interrupted");
		}
		if (response.statusCode() / 100 != 2) {
			throw new LlmCallException("http " + response.statusCode());
		}
		try {
			ChatResponse parsed = json.readValue(response.body(), ChatResponse.class);
			String content = parsed.choices().get(0).message().content();
			if (content == null || content.isBlank()) {
				throw new LlmCallException("empty content");
			}
			return content.trim();
		}
		catch (LlmCallException e) {
			throw e;
		}
		catch (RuntimeException e) {
			throw new LlmCallException("unparseable response");
		}
	}

}
