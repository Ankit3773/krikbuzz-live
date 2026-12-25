package com.krikbuzz.ai;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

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

	/** BEFORE_HEADERS: no reply at all. AFTER_HEADERS: a 200 whose body never comes. */
	private enum Hang { NO, BEFORE_HEADERS, AFTER_HEADERS }

	private volatile Hang geminiHangs = Hang.NO;

	private final ExecutorService serverThreads = Executors.newCachedThreadPool();

	private volatile int groqStatus = 200;

	private volatile String geminiReply = ok("from-gemini");

	@BeforeEach
	void start() throws IOException {
		server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		server.createContext("/gemini/chat/completions", this::gemini);
		server.createContext("/groq/chat/completions", (ex) -> {
			read(ex, groqBodies);
			respond(ex, groqStatus, ok("from-groq"));
		});
		server.setExecutor(serverThreads); // the default is one thread, and a hanging call would block the next
		server.start();
	}

	@AfterEach
	void stop() {
		serverThreads.shutdownNow();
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
	void gemini429FallsBackToGroqWithItsOwnReasoningEffort() {
		geminiStatus = 429;

		assertThat(client("g-key", "q-key", 10).complete(LlmJob.ASK, "sys", "user")).contains("from-groq");
		assertThat(groqBodies.get(0)).contains("\"model\":\"groq-model\"").contains("\"reasoning_effort\":\"low\"");
	}

	@Test
	void aHangingGeminiLeavesTimeForGroq() {
		geminiHangs = Hang.BEFORE_HEADERS;

		assertThat(client("g-key", "q-key", 10).complete(LlmJob.MODERATION, "sys", "user")).contains("from-groq");
	}

	@Test
	void aReplyThatStopsAfterTheHeadersAlsoLeavesTimeForGroq() {
		geminiHangs = Hang.AFTER_HEADERS;

		assertThat(client("g-key", "q-key", 10).complete(LlmJob.MODERATION, "sys", "user")).contains("from-groq");
	}

	@Test
	void aHangingOnlyProviderStillEndsAtTheJobsLimit() {
		geminiHangs = Hang.AFTER_HEADERS;
		long start = System.nanoTime();

		assertThat(client("g-key", "", 10).complete(LlmJob.MODERATION, "sys", "user")).isEmpty();
		assertThat(Duration.ofNanos(System.nanoTime() - start)).isBetween(Duration.ofMillis(2400), Duration.ofMillis(4000));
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

	@Test
	void commentaryStopsAtItsOwnLimitAndLeavesTheRestForAsk() {
		LlmClient llm = client("g-key", "q-key", 3, "commentary-model"); // one model for everything; commentary may use 2

		assertThat(llm.complete(LlmJob.COMMENTARY, "sys", "user")).contains("from-gemini");
		assertThat(llm.complete(LlmJob.COMMENTARY, "sys", "user")).contains("from-gemini");
		assertThat(llm.complete(LlmJob.COMMENTARY, "sys", "user")).isEmpty();
		assertThat(llm.complete(LlmJob.ASK, "sys", "user")).contains("from-gemini");
		assertThat(llm.complete(LlmJob.ASK, "sys", "user")).contains("from-groq");
	}

	@Test
	void commentaryNeverUsesGroqsFewCalls() {
		geminiStatus = 429;

		assertThat(client("g-key", "q-key", 10).complete(LlmJob.COMMENTARY, "sys", "user")).isEmpty();
		assertThat(groqBodies).isEmpty();
	}

	private LlmClient client(String geminiKey, String groqKey, int budget) {
		return client(geminiKey, groqKey, budget, "general-model");
	}

	private LlmClient client(String geminiKey, String groqKey, int budget, String generalModel) {
		String base = "http://127.0.0.1:" + server.getAddress().getPort();
		KrikbuzzProperties props = new KrikbuzzProperties(null, null, null, new KrikbuzzProperties.Ai(
				new KrikbuzzProperties.Ai.Gemini(base + "/gemini", geminiKey, "commentary-model", generalModel, "minimal", budget, 2),
				new KrikbuzzProperties.Ai.Groq(base + "/groq", groqKey, "groq-model", "low")));
		return new FailoverLlmClient(props, JsonMapper.builder().build(), Clock.systemUTC());
	}

	private static String ok(String content) {
		return "{\"id\":\"x\",\"choices\":[{\"index\":0,\"message\":{\"role\":\"assistant\",\"content\":\"" + content + "\"}}]}";
	}

	private void gemini(HttpExchange ex) throws IOException {
		read(ex, geminiBodies);
		if (geminiHangs != Hang.NO) {
			if (geminiHangs == Hang.AFTER_HEADERS) {
				ex.sendResponseHeaders(200, 100);
				ex.getResponseBody().flush();
			}
			try {
				Thread.sleep(30_000); // until the test ends and interrupts it
			}
			catch (InterruptedException e) {
				Thread.currentThread().interrupt();
			}
			return;
		}
		respond(ex, geminiStatus, geminiReply);
	}

	private static void read(HttpExchange ex, List<String> bodies) throws IOException {
		bodies.add(new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
	}

	private static void respond(HttpExchange ex, int status, String reply) throws IOException {
		byte[] out = reply.getBytes(StandardCharsets.UTF_8);
		ex.getResponseHeaders().add("Content-Type", "application/json");
		ex.sendResponseHeaders(status, out.length);
		ex.getResponseBody().write(out);
		ex.close();
	}

}
