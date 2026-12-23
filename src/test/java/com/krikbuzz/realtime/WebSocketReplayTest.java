package com.krikbuzz.realtime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;

import com.krikbuzz.support.LiveMatchTestBase;
import com.krikbuzz.support.TestSocket;

/** M3: a reconnecting fan sends its last seq and gets every missed ball, in order, then live balls. */
class WebSocketReplayTest extends LiveMatchTestBase {

	@Test
	void reconnectWithSinceGetsExactlyTheMissedBallsThenLiveOnes() throws Exception {
		long k;
		try (TestSocket first = TestSocket.connect(port, "matchId=demo")) {
			awaitSubscribers(1);
			runner.bowlNow(3);
			List<TestSocket.Received> got = first.take(3, Duration.ofSeconds(5));
			k = seqs(got).get(2);
		}

		runner.bowlNow(5); // missed while disconnected

		try (TestSocket again = TestSocket.connect(port, "matchId=demo&since=" + k)) {
			awaitSubscribers(1);
			runner.bowlNow(2); // live after reconnecting
			List<TestSocket.Received> got = again.take(7, Duration.ofSeconds(5));
			assertThat(seqs(got)).containsExactlyElementsOf(range(k + 1, k + 7));
			assertThat(again.quietFor(Duration.ofMillis(300))).as("no duplicates").isTrue();
		}
	}

	@Test
	void unknownMatchIsRejectedAtHandshake() {
		assertThatThrownBy(() -> TestSocket.open(port, "matchId=nope", new TestSocket()).get(5, TimeUnit.SECONDS))
			.isInstanceOf(ExecutionException.class);
	}

	@Test
	void nonNumericSinceIsRejectedAtHandshake() {
		assertThatThrownBy(() -> TestSocket.open(port, "matchId=demo&since=abc", new TestSocket()).get(5, TimeUnit.SECONDS))
			.isInstanceOf(ExecutionException.class);
	}

}
