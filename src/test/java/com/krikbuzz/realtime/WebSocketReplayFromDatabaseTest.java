package com.krikbuzz.realtime;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;

import com.krikbuzz.support.LiveMatchTestBase;
import com.krikbuzz.support.TestSocket;

/** With a ring of only 20 balls, a reconnect from far back must be replayed from Postgres, still in order with no gaps. */
@TestPropertySource(properties = "krikbuzz.hub.ring-size=20")
class WebSocketReplayFromDatabaseTest extends LiveMatchTestBase {

	@Test
	void replayOlderThanTheRingComesFromTheDatabase() throws Exception {
		runner.bowlNow(30); // ring now holds only seq 11..30

		try (TestSocket socket = TestSocket.connect(port, "matchId=demo&since=2")) {
			awaitSubscribers(1);
			runner.bowlNow(2);
			List<TestSocket.Received> got = socket.take(30, Duration.ofSeconds(5));
			assertThat(seqs(got)).containsExactlyElementsOf(range(3, 32));
			assertThat(socket.quietFor(Duration.ofMillis(300))).isTrue();
		}
	}

}
