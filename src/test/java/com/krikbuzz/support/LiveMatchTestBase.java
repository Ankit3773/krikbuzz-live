package com.krikbuzz.support;

import java.time.Duration;
import java.util.List;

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

import tools.jackson.databind.json.JsonMapper;

/** Full app on a random port with real Postgres; each test starts from "demo, no balls". */
@Import(TestcontainersConfiguration.class)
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

	@BeforeEach
	protected void freshMatch() throws Exception {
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

}
