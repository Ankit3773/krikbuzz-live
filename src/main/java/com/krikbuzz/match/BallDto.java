package com.krikbuzz.match;

import java.time.Instant;

import com.krikbuzz.match.score.ScoreCalculator;

/**
 * The ball message, exactly as REQUIREMENTS.md defines it: sent on the WebSocket and returned by
 * GET /api/matches/{id}/balls. runs = runs off the bat; score = the snapshot after this delivery.
 */
public record BallDto(String type, long seq, String matchId, int cycle, int innings, int over, int ballInOver,
		boolean legal, String batter, String bowler, int runs, int extras, String extraType, boolean wicket,
		String wicketKind, Score score, String commentary, String commentarySource, Instant ts) {

	public record Score(int runs, int wickets, String overs, double runRate, Integer target) {
	}

	public static BallDto from(Ball b) {
		Score score = new Score(b.getTeamRuns(), b.getTeamWickets(), ScoreCalculator.oversText(b.getLegalBalls()),
				ScoreCalculator.runRate(b.getTeamRuns(), b.getLegalBalls()), b.getTarget());
		return new BallDto("ball", b.getSeq(), b.getMatchId(), b.getCycle(), b.getInnings(), b.getOverNo(),
				b.getBallInOver(), b.isLegal(), b.getBatter(), b.getBowler(), b.getRunsBat(), b.getExtras(),
				b.getExtraType(), b.isWicket(), b.getWicketKind(), score, b.getCommentary(), b.getCommentarySource(),
				b.getCreatedAt());
	}

	/** The same ball with different commentary (an AI line that replaced the template). */
	public BallDto withCommentary(String text, String source) {
		return new BallDto(type, seq, matchId, cycle, innings, over, ballInOver, legal, batter, bowler, runs, extras,
				extraType, wicket, wicketKind, score, text, source, ts);
	}

}
