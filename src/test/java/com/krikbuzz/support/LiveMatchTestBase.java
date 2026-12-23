package com.krikbuzz.support;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

import com.krikbuzz.TestcontainersConfiguration;
import com.krikbuzz.match.BallDto;
import com.krikbuzz.realtime.MatchHubRegistry;
import com.krikbuzz.sim.SimulatorRunner;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/** Full app on a random port with real Postgres; each test starts from "demo, no balls, no predictions". */
@Import({ TestcontainersConfiguration.class, FakeLlmConfig.class })
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
public abstract class LiveMatchTestBase {

	@Value("${local.server.port}")
	protected int port;

	@Autowired
	protected SimulatorRunner runner;

	@Autowired
	protected MatchHubRegistry hubs;

	@Autowired
	protected JdbcTemplate jdbc;

	@Autowired
	protected JsonMapper json;

	/** Scripted LLM (no network). Reset before every test: by default every job is "unavailable". */
	@Autowired
	protected FakeLlmClient llm;

	protected final HttpClient http = HttpClient.newHttpClient();

	@BeforeEach
	protected void freshMatch() throws Exception {
		llm.reset();
		DemoMatchReset.reset(jdbc);
		runner.rebuild();
		hubs.reload();
	}

	protected BallDto ball(TestSocket.Received r) {
		return json.readValue(r.text(), BallDto.class);
	}

	protected List<Long> seqs(List<TestSocket.Received> received) {
		return received.stream().map(this::ball).map(BallDto::seq).toList();
	}

	/** The server subscribes a session just after the client's handshake completes; wait until it has. */
	protected void awaitSubscribers(int n) throws InterruptedException {
		long deadline = System.nanoTime() + Duration.ofSeconds(5).toNanos();
		while (hubs.hub("demo").orElseThrow().subscriberCount() < n) {
			if (System.nanoTime() > deadline) {
				throw new AssertionError("Only " + hubs.hub("demo").orElseThrow().subscriberCount() + " of " + n + " subscribed");
			}
			Thread.sleep(10);
		}
	}

	protected static List<Long> range(long fromInclusive, long toInclusive) {
		return java.util.stream.LongStream.rangeClosed(fromInclusive, toInclusive).boxed().toList();
	}

	protected HttpResponse<String> get(String path) throws Exception {
		return http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).GET().build(),
				HttpResponse.BodyHandlers.ofString());
	}

	protected HttpResponse<String> post(String path, String body, String token) throws Exception {
		HttpRequest.Builder b = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
			.header("Content-Type", "application/json")
			.POST(HttpRequest.BodyPublishers.ofString(body));
		if (token != null) {
			b.header("Authorization", "Bearer " + token);
		}
		return http.send(b.build(), HttpResponse.BodyHandlers.ofString());
	}

	protected Map<String, Object> jsonBody(HttpResponse<String> r) {
		return json.readValue(r.body(), new TypeReference<Map<String, Object>>() {
		});
	}

	/** Signs up a new fan with a random email and returns their token. */
	protected String newFanToken(String name) throws Exception {
		String email = "fan-" + UUID.randomUUID() + "@example.com";
		HttpResponse<String> r = post("/api/auth/signup",
				"{\"email\":\"" + email + "\",\"password\":\"password123\",\"name\":\"" + name + "\"}", null);
		if (r.statusCode() != 201) {
			throw new AssertionError("signup failed: " + r.statusCode() + " " + r.body());
		}
		return (String) jsonBody(r).get("token");
	}

}
