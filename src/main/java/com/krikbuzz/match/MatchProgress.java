package com.krikbuzz.match;

import java.util.Optional;

import com.krikbuzz.match.score.ScoreCalculator;

/** Which cycle and innings are being played right now, worked out from the latest stored ball. */
public final class MatchProgress {

	public record Current(int cycle, int innings) {
	}

	private MatchProgress() {
	}

	public static Current current(Match match, Optional<Ball> latest) {
		if (latest.isEmpty()) {
			return new Current(match.getCycle(), 1);
		}
		Ball b = latest.get();
		if (!inningsEnded(b)) {
			return new Current(b.getCycle(), b.getInnings());
		}
		// The latest ball ended an innings: next is innings 2, or innings 1 of the next cycle.
		return b.getInnings() == 1 ? new Current(b.getCycle(), 2) : new Current(b.getCycle() + 1, 1);
	}

	/** Same end-of-innings rule as ScoreCalculator, read from the stored snapshot. */
	static boolean inningsEnded(Ball b) {
		return b.getTeamWickets() >= ScoreCalculator.MAX_WICKETS || b.getLegalBalls() >= ScoreCalculator.MAX_LEGAL_BALLS
				|| (b.getTarget() != null && b.getTeamRuns() >= b.getTarget());
	}

}
