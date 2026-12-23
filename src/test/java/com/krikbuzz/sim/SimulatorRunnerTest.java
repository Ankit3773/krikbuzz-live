package com.krikbuzz.sim;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.random.RandomGenerator;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

import com.krikbuzz.TestcontainersConfiguration;
import com.krikbuzz.match.Ball;
import com.krikbuzz.match.BallDto;
import com.krikbuzz.match.BallRepository;
import com.krikbuzz.match.MatchRepository;
import com.krikbuzz.match.score.ExtraType;
import com.krikbuzz.support.DemoMatchReset;

/** Real Postgres, simulator schedule off (test profile); balls are bowled with bowlNow. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class SimulatorRunnerTest {

	@Autowired
	SimulatorRunner runner;

	@Autowired
	BallRepository balls;

	@Autowired
	MatchRepository matches;

	@Autowired
	JdbcTemplate jdbc;

	@BeforeEach
	void cleanBefore() throws Exception {
		DemoMatchReset.reset(jdbc);
		runner.rebuild();
	}

	@AfterEach
	void cleanAfter() throws Exception {
		DemoMatchReset.reset(jdbc);
		runner.rebuild();
	}

	@Test
	void thirtyDeliveriesGetSeqOneToThirtyWithNoGaps() throws Exception {
		BallDto last = runner.bowlNow(30);

		List<Long> seqs = balls.findByMatchIdAndSeqGreaterThanOrderBySeqAsc("demo", 0).stream().map(Ball::getSeq).toList();
		assertThat(seqs).containsExactlyElementsOf(java.util.stream.LongStream.rangeClosed(1, 30).boxed().toList());
		assertThat(last.seq()).isEqualTo(30);
		assertThat(last.type()).isEqualTo("ball");
		assertThat(matches.findById("demo").orElseThrow().getLastSeq()).isEqualTo(30);
	}

	@Test
	void storedSnapshotMatchesTheReturnedBall() throws Exception {
		BallDto last = runner.bowlNow(12);
		Ball stored = balls.findTopByMatchIdOrderBySeqDesc("demo").orElseThrow();

		assertThat(stored.getTeamRuns()).isEqualTo(last.score().runs());
		assertThat(stored.getTeamWickets()).isEqualTo((short) last.score().wickets());
		assertThat(stored.getCommentarySource()).isEqualTo("TEMPLATE");
		assertThat(stored.getCommentary()).isNotBlank();
	}

	@Test
	void restartRebuildsTheSameStateAndContinuesFromSeqThirtyOne() throws Exception {
		runner.bowlNow(30);
		MatchEngine before = runner.engine();

		List<PlayedBall> stored = balls.findByMatchIdAndCycleOrderBySeqAsc("demo", 1).stream()
			.map((b) -> new PlayedBall(b.getInnings(), b.getRunsBat(),
					b.getExtraType() == null ? ExtraType.NONE : ExtraType.valueOf(b.getExtraType()), b.isWicket(),
					b.getWicketKind(), b.getBowler()))
			.toList();
		MatchEngine fresh = new MatchEngine(RandomGenerator.of("L64X128MixRandom"));
		fresh.rebuild(1, stored);
		assertThat(fresh.state()).isEqualTo(before.state());

		runner.rebuild(); // what happens on a real restart
		BallDto next = runner.bowlNow(1);
		assertThat(next.seq()).isEqualTo(31);
		assertThat(runner.engine().state().runs()).isGreaterThanOrEqualTo(0);
	}

}
