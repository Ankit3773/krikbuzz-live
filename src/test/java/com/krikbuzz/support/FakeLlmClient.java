package com.krikbuzz.support;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Function;

import com.krikbuzz.ai.LlmClient;
import com.krikbuzz.ai.LlmJob;

/** Scripted LLM for tests: no network, ever. Default answer for every job is "unavailable" (empty). */
public class FakeLlmClient implements LlmClient {

	public record Call(LlmJob job, String system, String user) {
	}

	private final Map<LlmJob, Function<String, Optional<String>>> scripts = new ConcurrentHashMap<>();

	private final List<Call> calls = new CopyOnWriteArrayList<>();

	public void answer(LlmJob job, String reply) {
		scripts.put(job, (user) -> Optional.of(reply));
	}

	/** Reply computed from the user message, e.g. to echo something back or to simulate slowness. */
	public void script(LlmJob job, Function<String, Optional<String>> reply) {
		scripts.put(job, reply);
	}

	public void fail(LlmJob job) {
		scripts.put(job, (user) -> Optional.empty());
	}

	public List<Call> calls(LlmJob job) {
		return calls.stream().filter((c) -> c.job() == job).toList();
	}

	public void reset() {
		scripts.clear();
		calls.clear();
	}

	@Override
	public Optional<String> complete(LlmJob job, String system, String user) {
		calls.add(new Call(job, system, user));
		return scripts.getOrDefault(job, (u) -> Optional.empty()).apply(user);
	}

}
