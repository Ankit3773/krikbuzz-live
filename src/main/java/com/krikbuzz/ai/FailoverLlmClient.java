package com.krikbuzz.ai;

import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import com.krikbuzz.common.config.KrikbuzzProperties;

import tools.jackson.databind.json.JsonMapper;

/**
 * Gemini first, Groq second. Any failure (429, 5xx, timeout, bad response) moves to the next provider; a
 * provider with no key or model is skipped; Gemini is skipped once today's budget for that model is spent.
 * The job's timeout covers the whole call, failover included. While another provider is waiting, a call may
 * use at most half of the time left, so a provider that hangs can't use up the backup's turn.
 * Never throws; logs never include a key.
 */
@Component
public class FailoverLlmClient implements LlmClient {

	private static final Logger log = LoggerFactory.getLogger(FailoverLlmClient.class);

	private record Provider(OpenAiCompatibleClient client, String commentaryModel, String generalModel,
			boolean budgeted) {

		String modelFor(LlmJob job) {
			return job == LlmJob.COMMENTARY ? commentaryModel : generalModel;
		}

	}

	/** Commentary runs all day and Ask doesn't: it must leave a fifth of the day's calls for Ask and chat. */
	private static final double COMMENTARY_SHARE = 0.8;

	private final List<Provider> providers = new ArrayList<>();

	private final DailyBudget budget;

	public FailoverLlmClient(KrikbuzzProperties props, JsonMapper json, Clock clock) {
		KrikbuzzProperties.Ai ai = props.ai();
		KrikbuzzProperties.Ai.Gemini g = ai == null ? null : ai.gemini();
		KrikbuzzProperties.Ai.Groq q = ai == null ? null : ai.groq();
		this.budget = new DailyBudget(clock, g == null ? 0 : g.dailyBudget());
		if (g != null && present(g.apiKey())) {
			providers.add(new Provider(new OpenAiCompatibleClient("gemini", g.baseUrl(), g.apiKey(), g.reasoningEffort(), json),
					g.commentaryModel(), g.generalModel(), true));
		}
		if (q != null && present(q.apiKey()) && present(q.model())) {
			providers.add(new Provider(new OpenAiCompatibleClient("groq", q.baseUrl(), q.apiKey(), q.reasoningEffort(), json),
					q.model(), q.model(), false));
		}
		log.info("LLM providers configured: {}", providers.stream().map((p) -> p.client().name()).toList());
	}

	@Override
	public Optional<String> complete(LlmJob job, String system, String user) {
		long deadline = System.nanoTime() + job.timeout().toNanos();
		for (int i = 0; i < providers.size(); i++) {
			Provider p = providers.get(i);
			String model = p.modelFor(job);
			if (!present(model)) {
				continue;
			}
			if (p.budgeted() && !budget.tryAcquire(model, job == LlmJob.COMMENTARY ? COMMENTARY_SHARE : 1)) {
				log.info("llm provider={} job={} skipped: daily budget used", p.client().name(), job);
				continue;
			}
			long left = deadline - System.nanoTime();
			if (left < Duration.ofMillis(200).toNanos()) {
				log.warn("llm job={} out of time before provider={}", job, p.client().name());
				break;
			}
			boolean last = i == providers.size() - 1;
			Duration limit = Duration.ofNanos(last ? left : left / 2);
			long start = System.nanoTime();
			try {
				String text = p.client().complete(model, job, system, user, limit);
				log.info("llm provider={} job={} ok in {} ms", p.client().name(), job, (System.nanoTime() - start) / 1_000_000);
				return Optional.of(text);
			}
			catch (OpenAiCompatibleClient.LlmCallException e) {
				log.warn("llm provider={} job={} failed in {} ms: {}", p.client().name(), job,
						(System.nanoTime() - start) / 1_000_000, e.getMessage());
			}
			catch (RuntimeException e) {
				log.warn("llm provider={} job={} unexpected error: {}", p.client().name(), job, e.toString());
			}
		}
		return Optional.empty();
	}

	private static boolean present(String s) {
		return s != null && !s.isBlank();
	}

}
