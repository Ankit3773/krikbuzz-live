package com.krikbuzz.match;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import com.krikbuzz.TestcontainersConfiguration;
import com.krikbuzz.support.DemoMatchReset;

/** V1 against real Postgres: the seed row exists, and the database refuses a duplicate seq. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@Transactional
class MatchRepositoryTest {

	@Autowired
	MatchRepository matches;

	@Autowired
	BallRepository balls;

	@Autowired
	JdbcTemplate jdbc;

	@BeforeEach
	void cleanDatabase() {
		DemoMatchReset.reset(jdbc); // inside the test transaction, so it is rolled back afterwards
	}

	@Test
	void demoMatchIsSeeded() {
		Match demo = matches.findById("demo").orElseThrow();

		assertThat(demo.getTeamA()).isEqualTo("Mumbai Mavericks");
		assertThat(demo.getTeamB()).isEqualTo("Delhi Dynamos");
		assertThat(demo.getLastSeq()).isZero();
		assertThat(demo.getCycle()).isEqualTo(1);
	}

	@Test
	void lockingQueryLoadsTheMatch() {
		assertThat(matches.findByIdForUpdate("demo")).isPresent();
	}

	@Test
	void duplicateSeqForSameMatchIsRejected() {
		balls.saveAndFlush(ball(1));

		assertThatThrownBy(() -> balls.saveAndFlush(ball(1))).isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	void ballsAfterSeqComeBackInOrder() {
		balls.saveAndFlush(ball(1));
		balls.saveAndFlush(ball(2));
		balls.saveAndFlush(ball(3));

		assertThat(balls.findByMatchIdAndSeqGreaterThanOrderBySeqAsc("demo", 1)).extracting(Ball::getSeq)
			.containsExactly(2L, 3L);
	}

	private static Ball ball(long seq) {
		Ball b = new Ball();
		b.setMatchId("demo");
		b.setSeq(seq);
		b.setCycle(1);
		b.setInnings((short) 1);
		b.setOverNo((short) 0);
		b.setBallInOver((short) seq);
		b.setLegal(true);
		b.setBatter("Batter A");
		b.setBowler("Bowler B");
		b.setRunsBat((short) 1);
		b.setExtras((short) 0);
		b.setWicket(false);
		b.setTeamRuns((int) seq);
		b.setTeamWickets((short) 0);
		b.setLegalBalls((short) seq);
		b.setCommentary("Pushed into the gap for one.");
		b.setCommentarySource("TEMPLATE");
		b.setCreatedAt(Instant.parse("2026-12-23T12:00:00Z"));
		return b;
	}

}
