package com.krikbuzz.sim;

import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.random.RandomGenerator;

import jakarta.annotation.PreDestroy;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import com.krikbuzz.ai.CommentaryService;
import com.krikbuzz.common.config.KrikbuzzProperties;
import com.krikbuzz.match.Ball;
import com.krikbuzz.match.BallDto;
import com.krikbuzz.match.BallRepository;
import com.krikbuzz.match.BallService;
import com.krikbuzz.match.Match;
import com.krikbuzz.match.MatchRepository;
import com.krikbuzz.match.score.ExtraType;
import com.krikbuzz.prediction.LeaderboardPublisher;

/**
 * Bowls the demo match: ONE thread, one ball every krikbuzz.simulator.interval-ms. Everything that
 * bowls (the schedule and /simulate) runs on this same thread, so balls are created and published
 * strictly in seq order.
 */
@Component
public class SimulatorRunner {

	public static final String MATCH_ID = "demo";

	private static final Logger log = LoggerFactory.getLogger(SimulatorRunner.class);

	private final ScheduledExecutorService thread = Executors.newSingleThreadScheduledExecutor((r) -> {
		Thread t = new Thread(r, "simulator");
		t.setDaemon(true);
		return t;
	});

	private final BallService ballService;

	private final MatchRepository matches;

	private final BallRepository balls;

	private final BallPublisher publisher;

	private final KrikbuzzProperties props;

	private final LeaderboardPublisher leaderboard;

	private final CommentaryService commentary;

	private MatchEngine engine;

	public SimulatorRunner(BallService ballService, MatchRepository matches, BallRepository balls,
			BallPublisher publisher, KrikbuzzProperties props, LeaderboardPublisher leaderboard,
			CommentaryService commentary) {
		this.ballService = ballService;
		this.matches = matches;
		this.balls = balls;
		this.publisher = publisher;
		this.props = props;
		this.leaderboard = leaderboard;
		this.commentary = commentary;
	}

	/** On startup: rebuild the match from the database, then start the schedule (unless disabled, as in tests). */
	@EventListener(ApplicationReadyEvent.class)
	public void start() throws Exception {
		runOnSimulatorThread(this::rebuildFromDb);
		if (props.simulator().enabled()) {
			long interval = props.simulator().intervalMs();
			thread.scheduleWithFixedDelay(this::tick, interval, interval, TimeUnit.MILLISECONDS);
			log.info("Simulator started: one ball every {} ms", interval);
		}
	}

	/** Bowls n balls now, on the simulator thread, and waits for them. Used by /simulate and by tests. */
	public BallDto bowlNow(int n) throws Exception {
		return thread.submit(() -> {
			BallDto last = null;
			for (int i = 0; i < n; i++) {
				last = bowlOne();
			}
			return last;
		}).get();
	}

	/** Re-reads the current cycle from the database. Also used after a failed tick and by tests. */
	public void rebuild() throws Exception {
		runOnSimulatorThread(this::rebuildFromDb);
	}

	MatchEngine engine() {
		return engine;
	}

	private void tick() {
		try {
			bowlOne();
		}
		catch (Exception e) {
			// One bad tick must not stop the match: log it, resync with the database, carry on.
			log.error("Simulator tick failed; rebuilding from the database", e);
			try {
				rebuildFromDb();
			}
			catch (Exception again) {
				log.error("Rebuild failed; will retry on the next tick", again);
			}
		}
	}

	private BallDto bowlOne() {
		// Commentary for the over about to be bowled (no-op if already asked); after this ball, for the next over.
		commentary.requestIfNeeded(MATCH_ID, engine.currentOverPlan());
		PlannedDelivery d = engine.nextDelivery();
		BallDto ball = ballService.bowlNext(MATCH_ID, d); // commits before returning
		publisher.publish(ball);
		if (d.result().overComplete() || d.result().inningsComplete()) {
			// Points were saved in the same commit as this ball; push only if someone predicted this over.
			leaderboard.overScored(MATCH_ID, d.cycle(), d.innings(), d.result().overIndex());
		}
		if (engine.atOverStart()) {
			commentary.requestIfNeeded(MATCH_ID, engine.currentOverPlan()); // ~1 ball's head start on the LLM
		}
		return ball;
	}

	private void rebuildFromDb() {
		Match match = matches.findById(MATCH_ID).orElseThrow(() -> new IllegalStateException("demo match missing"));
		List<PlayedBall> played = balls.findByMatchIdAndCycleOrderBySeqAsc(MATCH_ID, match.getCycle())
			.stream()
			.map(SimulatorRunner::toPlayed)
			.toList();
		MatchEngine fresh = new MatchEngine(RandomGenerator.of("L64X128MixRandom"));
		fresh.rebuild(match.getCycle(), played);
		engine = fresh;
		commentary.reset(); // lines written for the old engine's plan no longer match
		log.info("Match rebuilt: cycle {}, {} balls replayed", match.getCycle(), played.size());
	}

	private static PlayedBall toPlayed(Ball b) {
		ExtraType extra = b.getExtraType() == null ? ExtraType.NONE : ExtraType.valueOf(b.getExtraType());
		return new PlayedBall(b.getInnings(), b.getRunsBat(), extra, b.isWicket(), b.getWicketKind(), b.getBowler());
	}

	private void runOnSimulatorThread(Runnable task) throws Exception {
		try {
			thread.submit(task).get();
		}
		catch (ExecutionException e) {
			throw (e.getCause() instanceof Exception ex) ? ex : e;
		}
	}

	@PreDestroy
	void stop() {
		thread.shutdownNow();
	}

}
