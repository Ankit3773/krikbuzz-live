package com.krikbuzz.prediction;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.Test;

import com.krikbuzz.support.LiveMatchTestBase;
import com.krikbuzz.support.TestSocket;

/** M4 over real HTTP against real Postgres: placing, locking, duplicates, scoring and the leaderboard. */
class PredictionApiTest extends LiveMatchTestBase {

	private HttpResponse<String> predict(String token, int innings, int over, String bucket) throws Exception {
		return post("/api/matches/demo/predictions",
				"{\"innings\":" + innings + ",\"over\":" + over + ",\"bucket\":\"" + bucket + "\"}", token);
	}

	private int latestOver() {
		return jdbc.queryForObject("SELECT over_no FROM balls ORDER BY seq DESC LIMIT 1", Integer.class);
	}

	@Test
	void tenIdenticalRequestsAtOnceGiveOne201AndNine409() throws Exception {
		String token = newFanToken("Racer");
		CountDownLatch go = new CountDownLatch(1);
		ExecutorService pool = Executors.newFixedThreadPool(10);
		try {
			List<Future<Integer>> results = new ArrayList<>();
			for (int i = 0; i < 10; i++) {
				results.add(pool.submit(() -> {
					go.await();
					return predict(token, 1, 0, "6-10").statusCode();
				}));
			}
			go.countDown();
			List<Integer> codes = new ArrayList<>();
			for (Future<Integer> f : results) {
				codes.add(f.get());
			}
			assertThat(codes).containsOnly(201, 409);
			assertThat(codes.stream().filter((c) -> c == 201).count()).isEqualTo(1);
			assertThat(jdbc.queryForObject("SELECT count(*) FROM predictions", Long.class)).isEqualTo(1);
		}
		finally {
			pool.shutdownNow();
		}
	}

	@Test
	void overThatStartedIsLockedAndTheNextOneIsOpen() throws Exception {
		String token = newFanToken("Locker");
		runner.bowlNow(3); // over 0 is now under way
		int current = latestOver();

		assertThat(predict(token, 1, current, "6-10").statusCode()).isEqualTo(409);
		HttpResponse<String> next = predict(token, 1, current + 1, "6-10");
		assertThat(next.statusCode()).isEqualTo(201);
		assertThat(jsonBody(next)).containsEntry("over", current + 1).containsEntry("bucket", "6-10").containsEntry("status", "OPEN");
	}

	@Test
	void wrongInningsIs409AndBadInputIs400AndNoLoginIs401() throws Exception {
		String token = newFanToken("Checker");

		assertThat(predict(token, 2, 3, "6-10").statusCode()).isEqualTo(409);
		assertThat(predict(token, 1, 20, "6-10").statusCode()).isEqualTo(400);
		assertThat(predict(token, 1, 3, "5-10").statusCode()).isEqualTo(400);
		assertThat(predict(null, 1, 3, "6-10").statusCode()).isEqualTo(401);
	}

	@Test
	void enDashBucketIsAcceptedAndStoredWithAHyphen() throws Exception {
		HttpResponse<String> r = predict(newFanToken("Dash"), 1, 4, "0\u20135");

		assertThat(r.statusCode()).isEqualTo(201);
		assertThat(jsonBody(r)).containsEntry("bucket", "0-5");
		assertThat(jdbc.queryForObject("SELECT bucket FROM predictions", String.class)).isEqualTo("0-5");
	}

	@Test
	void overIsScoredWhenItEndsAndTheLeaderboardIsPushedLive() throws Exception {
		String token = newFanToken("Scorer");
		runner.bowlNow(1);
		int target = latestOver() + 1;
		assertThat(predict(token, 1, target, "6-10").statusCode()).isEqualTo(201);

		try (TestSocket socket = TestSocket.connect(port, "matchId=demo")) {
			awaitSubscribers(1);
			// Bowl until the target over ends and its prediction gets points (an over is at most a few dozen balls).
			for (int i = 0; i < 40 && pointsOrNull() == null; i++) {
				runner.bowlNow(1);
			}
			assertThat(pointsOrNull()).as("over %d should have been scored", target).isNotNull();
			String pushed = socket.awaitMessageContaining("\"name\":\"Scorer\"", Duration.ofSeconds(5));
			assertThat(pushed).contains("\"type\":\"leaderboard\"");
		}

		Integer runs = jdbc.queryForObject(
				"SELECT COALESCE(SUM(runs_bat + extras), 0) FROM balls WHERE cycle = 1 AND innings = 1 AND over_no = ?",
				Integer.class, target);
		int expected = Bucket.points(Bucket.MID, Bucket.forRuns(runs));
		assertThat(jdbc.queryForObject("SELECT points FROM predictions", Integer.class)).isEqualTo(expected);

		HttpResponse<String> board = get("/api/matches/demo/leaderboard");
		assertThat(board.statusCode()).isEqualTo(200);
		assertThat(board.body()).contains("\"name\":\"Scorer\"").contains("\"points\":" + expected);
	}

	@Test
	void leaderboardRanksTiesTogetherAndUnknownMatchIs404() throws Exception {
		long a = userId("Asha");
		long b = userId("Bilal");
		long c = userId("Chen");
		insertScored(a, 0, 10);
		insertScored(b, 0, 10);
		insertScored(c, 0, 3);

		Map<Long, Integer> rankByUser = new HashMap<>();
		for (Map<String, Object> e : leaderboard()) {
			rankByUser.put(((Number) e.get("userId")).longValue(), ((Number) e.get("rank")).intValue());
		}
		assertThat(rankByUser).containsEntry(a, 1).containsEntry(b, 1).containsEntry(c, 3);
		assertThat(get("/api/matches/nope/leaderboard").statusCode()).isEqualTo(404);
	}

	private Integer pointsOrNull() {
		return jdbc.queryForObject("SELECT points FROM predictions LIMIT 1", Integer.class);
	}

	@SuppressWarnings("unchecked")
	private List<Map<String, Object>> leaderboard() throws Exception {
		return (List<Map<String, Object>>) jsonBody(get("/api/matches/demo/leaderboard")).get("leaderboard");
	}

	private long userId(String name) {
		return jdbc.queryForObject("INSERT INTO users (email, password_hash, name, role) VALUES (?, 'x', ?, 'FAN') RETURNING id",
				Long.class, name.toLowerCase() + "-" + java.util.UUID.randomUUID() + "@example.com", name);
	}

	private void insertScored(long userId, int over, int points) {
		jdbc.update("INSERT INTO predictions (user_id, match_id, cycle, innings, over_no, bucket, points) VALUES (?, 'demo', 1, 1, ?, '6-10', ?)",
				userId, over, points);
	}

}
