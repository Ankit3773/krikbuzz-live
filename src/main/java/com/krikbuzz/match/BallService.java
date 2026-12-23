package com.krikbuzz.match;

import java.time.Clock;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.krikbuzz.match.score.ApplyResult;
import com.krikbuzz.match.score.ExtraType;
import com.krikbuzz.match.score.InningsState;
import com.krikbuzz.ai.CommentaryStore;
import com.krikbuzz.prediction.PredictionScoring;
import com.krikbuzz.sim.PlannedDelivery;

/** Stores one delivery: the only place a seq is ever assigned. */
@Service
public class BallService {

	private final MatchRepository matches;

	private final BallRepository balls;

	private final Clock clock;

	private final PredictionScoring scoring;

	private final CommentaryStore commentary;

	public BallService(MatchRepository matches, BallRepository balls, Clock clock, PredictionScoring scoring,
			CommentaryStore commentary) {
		this.matches = matches;
		this.balls = balls;
		this.clock = clock;
		this.scoring = scoring;
		this.commentary = commentary;
	}

	/**
	 * Lock the match row → next seq → insert the ball with its score snapshot → move last_seq on, all in
	 * one transaction. The caller publishes the returned ball only after this method returns, i.e. after commit.
	 */
	@Transactional
	public BallDto bowlNext(String matchId, PlannedDelivery d) {
		Match match = matches.findByIdForUpdate(matchId)
			.orElseThrow(() -> new IllegalStateException("No match " + matchId));

		// seq uses last_seq + 1 instead of a Postgres SEQUENCE because seq must have no gaps, and a rolled-back transaction leaves a hole in a SEQUENCE.
		long seq = match.getLastSeq() + 1;

		if (d.cycle() != match.getCycle()) {
			match.setPrevCycleStartSeq(match.getCycleStartSeq());
			match.setCycleStartSeq(seq);
			match.setCycle(d.cycle());
		}

		ApplyResult r = d.result();
		InningsState after = r.after();
		Ball ball = new Ball();
		ball.setMatchId(matchId);
		ball.setSeq(seq);
		ball.setCycle(d.cycle());
		ball.setInnings((short) d.innings());
		ball.setOverNo((short) r.overIndex());
		ball.setBallInOver((short) r.ballInOver());
		ball.setLegal(r.legal());
		ball.setBatter(d.batter());
		ball.setBowler(d.bowler());
		ball.setRunsBat((short) d.delivery().runsBat());
		ball.setExtras((short) d.delivery().extras());
		ball.setExtraType(d.delivery().extraType() == ExtraType.NONE ? null : d.delivery().extraType().name());
		ball.setWicket(d.delivery().wicket());
		ball.setWicketKind(d.delivery().wicketKind());
		ball.setTeamRuns(after.runs());
		ball.setTeamWickets((short) after.wickets());
		ball.setLegalBalls((short) after.legalBalls());
		ball.setTarget(after.target());
		// AI line if it's already written for this delivery, else a template line (an AI line may replace it later).
		Optional<String> aiLine = commentary.claim(CommentaryStore.key(d), seq);
		ball.setCommentary(aiLine.orElseGet(() -> TemplateCommentary.line(d.delivery(), d.batter(), d.bowler(), seq)));
		ball.setCommentarySource(aiLine.isPresent() ? "AI" : "TEMPLATE");
		ball.setCreatedAt(clock.instant());

		balls.save(ball);
		match.setLastSeq(seq);

		// Over (or innings) just ended: score its predictions in this same transaction, under the same lock.
		if (r.overComplete() || r.inningsComplete()) {
			scoring.scoreOver(matchId, d.cycle(), (short) d.innings(), (short) r.overIndex());
		}
		return BallDto.from(ball);
	}

}
