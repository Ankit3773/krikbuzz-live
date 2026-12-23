package com.krikbuzz.ai;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import com.krikbuzz.support.LiveMatchTestBase;
import com.krikbuzz.support.TestSocket;

/** AI commentary end to end, with a scripted LLM: inline lines, late lines, the guard, and no stalls. */
class CommentaryFlowTest extends LiveMatchTestBase {

	/** Answers with one line per delivery in the request; line(i) gives the text. Optional delay first. */
	private void scriptLines(long delayMs, java.util.function.IntFunction<String> line) {
		llm.script(LlmJob.COMMENTARY, (user) -> {
			sleep(delayMs);
			int n = user.split("\\{\"i\":", -1).length - 1;
			List<String> lines = new ArrayList<>();
			for (int i = 0; i < n; i++) {
				lines.add(line.apply(i));
			}
			return Optional.of(json.writeValueAsString(java.util.Map.of("lines", lines)));
		});
	}

	private String source(long seq) {
		return jdbc.queryForObject("SELECT commentary_source FROM balls WHERE seq = ?", String.class, seq);
	}

	private void awaitSource(long seq, String expected) throws InterruptedException {
		long deadline = System.nanoTime() + Duration.ofSeconds(5).toNanos();
		while (!expected.equals(source(seq))) {
			if (System.nanoTime() > deadline) {
				throw new AssertionError("ball " + seq + " never got " + expected + " commentary");
			}
			Thread.sleep(20);
		}
	}

	private void awaitCalls(int n) throws InterruptedException {
		long deadline = System.nanoTime() + Duration.ofSeconds(5).toNanos();
		while (llm.calls(LlmJob.COMMENTARY).size() < n) {
			if (System.nanoTime() > deadline) {
				throw new AssertionError("commentary LLM was never called");
			}
			Thread.sleep(20);
		}
		Thread.sleep(300); // let the reply be parsed and stored
	}

	@Test
	void nobodyWatchingMeansNoLlmCallAndTemplateLines() throws Exception {
		scriptLines(0, (i) -> "Lovely shot.");

		runner.bowlNow(8);

		assertThat(llm.calls(LlmJob.COMMENTARY)).isEmpty();
		assertThat(source(1)).isEqualTo("TEMPLATE");
	}

	@Test
	void linesReadyBeforeTheBallRideInsideIt() throws Exception {
		scriptLines(0, (i) -> "Lovely delivery, well played.");
		try (TestSocket fan = TestSocket.connect(port, "matchId=demo")) {
			awaitSubscribers(1);
			runner.bowlNow(1); // asks for over 1's lines, then bowls its first ball
			awaitCalls(1);

			runner.bowlNow(3);

			assertThat(List.of(source(2), source(3), source(4))).containsOnly("AI");
			assertThat(jdbc.queryForObject("SELECT commentary FROM balls WHERE seq = 2", String.class))
				.isEqualTo("Lovely delivery, well played.");
		}
	}

	@Test
	void lineArrivingAfterItsBallReplacesTheTemplateAndIsPushed() throws Exception {
		scriptLines(500, (i) -> "Late but lovely.");
		try (TestSocket fan = TestSocket.connect(port, "matchId=demo")) {
			awaitSubscribers(1);
			runner.bowlNow(1); // stored with a template line: the LLM is still "thinking"
			assertThat(source(1)).isEqualTo("TEMPLATE");

			String pushed = fan.awaitMessageContaining("\"type\":\"commentary\"", Duration.ofSeconds(5));

			assertThat(pushed).contains("\"seq\":1").contains("Late but lovely.").contains("\"source\":\"AI\"");
			awaitSource(1, "AI");
		}
		// A fan who connects later and replays from the hub's ring sees the AI line, not the old template.
		try (TestSocket late = TestSocket.connect(port, "matchId=demo&since=0")) {
			var replayed = ball(late.take(1, Duration.ofSeconds(5)).get(0));
			assertThat(replayed.commentary()).isEqualTo("Late but lovely.");
			assertThat(replayed.commentarySource()).isEqualTo("AI");
		}
	}

	@Test
	void lineWithAnInventedNumberKeepsItsTemplate() throws Exception {
		scriptLines(0, (i) -> i == 1 ? "Smashed for 99!" : "Neat and tidy.");
		try (TestSocket fan = TestSocket.connect(port, "matchId=demo")) {
			awaitSubscribers(1);
			runner.bowlNow(1);
			awaitCalls(1);

			runner.bowlNow(2);

			assertThat(source(2)).isEqualTo("TEMPLATE"); // delivery index 1 = seq 2: its line was rejected
			assertThat(source(3)).isEqualTo("AI");
		}
	}

	@Test
	void wrongNumberOfLinesKeepsEveryTemplate() throws Exception {
		llm.answer(LlmJob.COMMENTARY, "{\"lines\":[\"Only one line.\"]}");
		try (TestSocket fan = TestSocket.connect(port, "matchId=demo")) {
			awaitSubscribers(1);
			runner.bowlNow(1);
			awaitCalls(1);

			runner.bowlNow(3);

			assertThat(List.of(source(1), source(2), source(3), source(4))).containsOnly("TEMPLATE");
		}
	}

	@Test
	void aSlowLlmNeverDelaysTheFeed() throws Exception {
		scriptLines(3000, (i) -> "Slow line.");
		try (TestSocket fan = TestSocket.connect(port, "matchId=demo")) {
			awaitSubscribers(1);
			long start = System.nanoTime();

			runner.bowlNow(8); // crosses an over end, so two requests are in flight

			long ms = (System.nanoTime() - start) / 1_000_000;
			assertThat(ms).as("8 balls took %d ms", ms).isLessThan(2000);
			assertThat(fan.take(8, Duration.ofSeconds(2))).hasSize(8);
		}
	}

	private static void sleep(long ms) {
		try {
			Thread.sleep(ms);
		}
		catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
	}

}
