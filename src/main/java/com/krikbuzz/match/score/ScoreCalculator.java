package com.krikbuzz.match.score;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Pure T20 scoring rules: no Spring, no database, no randomness, no clock. Same input, same output,
 * so every rule is unit-tested and the match can be rebuilt by replaying stored deliveries.
 */
public final class ScoreCalculator {

	public static final int BALLS_PER_OVER = 6;

	public static final int MAX_LEGAL_BALLS = 120;

	public static final int MAX_WICKETS = 10;

	private ScoreCalculator() {
	}

	public static ApplyResult apply(InningsState s, Delivery d) {
		boolean legal = d.legal();
		int overIndex = s.legalBalls() / BALLS_PER_OVER;

		int runs = s.runs() + d.runsBat() + d.extras();
		int legalBalls = s.legalBalls() + (legal ? 1 : 0);
		int wickets = s.wickets();
		int striker = s.striker();
		int nonStriker = s.nonStriker();
		int nextBatter = s.nextBatter();

		if (d.wicket()) {
			// The out batter leaves; the next batter in the order takes strike.
			wickets++;
			striker = nextBatter;
			nextBatter++;
		}
		else if (legal && d.runsBat() % 2 == 1) {
			// Odd runs: the batters crossed, so strike changes. Extras never change strike here.
			int t = striker;
			striker = nonStriker;
			nonStriker = t;
		}

		int ballInOver = legal ? ((legalBalls - 1) % BALLS_PER_OVER) + 1 : s.legalBalls() % BALLS_PER_OVER;
		boolean overComplete = legal && legalBalls % BALLS_PER_OVER == 0;
		if (overComplete) {
			// New over from the other end: strike changes.
			int t = striker;
			striker = nonStriker;
			nonStriker = t;
		}

		boolean inningsComplete = wickets >= MAX_WICKETS || legalBalls >= MAX_LEGAL_BALLS
				|| (s.target() != null && runs >= s.target());

		InningsState after = new InningsState(s.innings(), runs, wickets, legalBalls, s.target(), striker, nonStriker,
				nextBatter);
		return new ApplyResult(after, legal, overIndex, ballInOver, overComplete, inningsComplete);
	}

	/** "3.4" = 3 completed overs and 4 legal balls. */
	public static String oversText(int legalBalls) {
		return (legalBalls / BALLS_PER_OVER) + "." + (legalBalls % BALLS_PER_OVER);
	}

	/** Runs per 6 legal balls, rounded half-up to 2 decimals; 0.00 before the first legal ball. */
	public static double runRate(int runs, int legalBalls) {
		if (legalBalls == 0) {
			return 0.00;
		}
		return BigDecimal.valueOf(runs * 6L)
			.divide(BigDecimal.valueOf(legalBalls), 2, RoundingMode.HALF_UP)
			.doubleValue();
	}

}
