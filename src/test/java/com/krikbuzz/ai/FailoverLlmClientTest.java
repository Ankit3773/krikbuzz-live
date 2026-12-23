package com.krikbuzz.ai;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.krikbuzz.common.config.KrikbuzzProperties;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import tools.jackson.databind.json.JsonMapper;

/** Failover against a local fake HTTP server standing in for Gemini and Groq. No real API is called. */
class FailoverLlmClientTest {

	private HttpServer server;

	private final List<String> geminiBodies = new CopyOnWriteArrayList<>();

	private final List<String> groqBodies = new CopyOnWriteArrayList<>();

	private volatile int geminiStatus = 200;

	private volatile int groqStatus = 200;

	private volatile String geminiReply = ok("from-gemini");

	@BeforeEach
	void start() throws IOException {
		server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		server.createContext("/gemini/chat/completions", (ex) -> respond(ex, geminiBodies, geminiStatus, geminiReply));
		server.createContext("/groq/chat/completions", (ex) -> respond(ex, groqBodies, groqStatus, ok("from-groq")));
		server.start();
	}

	@AfterEach
	void stop() {
		server.stop(0);
	}

	@Test
	void geminiAnswersAndGetsReasoningEffortWithTheJobsModel() {
		assertThat(client("g-key", "q-key", 10).complete(LlmJob.ASK, "sys", "user")).contains("from-gemini");

		assertThat(groqBodies).isEmpty();
		assertThat(geminiBodies.get(0)).contains("\"model\":\"general-model\"").contains("\"reasoning_effort\":\"minimal\"");
	}

	@Test
	void commentaryUsesTheCommentaryModel() {
		client("g-key", "q-key", 10).complete(LlmJob.COMMENTARY, "sys", "user");

		assertThat(geminiBodies.get(0)).contains("\"model\":\"commentary-model\"");
	}

	@Test
	void gemini429FallsBackToGroqWithoutReasoningEffort() {
		geminiStatus = 429;

		assertThat(client("g-key", "q-key", 10).complete(LlmJob.ASK, "sys", "user")).contains("from-groq");
		assertThat(groqBodies.get(0)).contains("\"model\":\"groq-model\"").doesNotContain("reasoning_effort");
	}

	@Test
	void unparseableGeminiResponseFallsBackToGroq() {
		geminiReply = "not json";

		assertThat(client("g-key", "q-key", 10).complete(LlmJob.ASK, "sys", "user")).contains("from-groq");
	}

	@Test
	void bothFailingGivesEmptyInsteadOfThrowing() {
		geminiStatus = 500;
		groqStatus = 503;

		assertThat(client("g-key", "q-key", 10).complete(LlmJob.ASK, "sys", "user")).isEmpty();
	}

	@Test
	void blankKeySkipsThatProvider() {
		assertThat(client("", "q-key", 10).complete(LlmJob.ASK, "sys", "user")).contains("from-groq");
		assertThat(geminiBodies).isEmpty();
	}

	@Test
	void noKeysAtAllGivesEmpty() {
		assertThat(client("", "", 10).complete(LlmJob.ASK, "sys", "user")).isEmpty();
	}

	@Test
	void spentDailyBudgetSkipsGemini() {
		LlmClient llm = client("g-key", "q-key", 1);

		assertThat(llm.complete(LlmJob.ASK, "sys", "user")).contains("from-gemini");
		assertThat(llm.complete(LlmJob.ASK, "sys", "user")).contains("from-groq");
		assertThat(geminiBodies).hasSize(1);
	}

	private LlmClient client(String geminiKey, String groqKey, int budget) {
		String base = "http://127.0.0.1:" + server.getAddress().getPort();
		KrikbuzzProperties props = new KrikbuzzProperties(null, null, null, new KrikbuzzProperties.Ai(
				new KrikbuzzProperties.Ai.Gemini(base + "/gemini", geminiKey, "commentary-model", "general-model", "minimal", budget),
				new KrikbuzzProperties.Ai.Groq(base + "/groq", groqKey, "groq-model")));
		return new FailoverLlmClient(props, JsonMapper.builder().build(), Clock.systemUTC());
	}

	private static String ok(String content) {
		return "{\"id\":\"x\",\"choices\":[{\"index\":0,\"message\":{\"role\":\"assistant\",\"content\":\"" + content + "\"}}]}";
	}

	private static void respond(HttpExchange ex, List<String> bodies, int status, String reply) throws IOException {
		bodies.add(new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
		byte[] out = reply.getBytes(StandardCharsets.UTF_8);
		ex.getResponseHeaders().add("Content-Type", "application/json");
		ex.sendResponseHeaders(status, out.length);
		ex.getResponseBody().write(out);
		ex.close();
	}

}
