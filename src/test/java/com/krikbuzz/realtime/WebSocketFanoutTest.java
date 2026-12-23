package com.krikbuzz.realtime;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.krikbuzz.match.BallDto;
import com.krikbuzz.support.LiveMatchTestBase;
import com.krikbuzz.support.TestSocket;

/** M3: 50 fans connected, every ball reaches every fan, in order, within 1 second. */
class WebSocketFanoutTest extends LiveMatchTestBase {

	@Test
	void fiftyClientsEachReceiveEveryBallInOrderWithinOneSecond() throws Exception {
		List<TestSocket> clients = new ArrayList<>();
		try {
			for (int i = 0; i < 50; i++) {
				clients.add(TestSocket.connect(port, "matchId=demo"));
			}
			awaitSubscribers(50);

			runner.bowlNow(5);

			for (TestSocket client : clients) {
				List<TestSocket.Received> got = client.take(5, Duration.ofSeconds(5));
				assertThat(seqs(got)).containsExactly(1L, 2L, 3L, 4L, 5L);
				for (TestSocket.Received r : got) {
					BallDto b = ball(r);
					assertThat(b.type()).isEqualTo("ball");
					assertThat(Duration.between(b.ts(), r.at())).isLessThan(Duration.ofSeconds(1));
				}
			}
		}
		finally {
			for (TestSocket c : clients) {
				c.close();
			}
		}
	}

}
