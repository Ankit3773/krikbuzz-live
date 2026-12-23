package com.krikbuzz.match.score;

/**
 * Score of one innings at a point in time. striker, nonStriker and nextBatter are positions in the
 * batting order (0-based). target is null in innings 1.
 */
public record InningsState(int innings, int runs, int wickets, int legalBalls, Integer target, int striker,
		int nonStriker, int nextBatter) {

	/** A fresh innings: openers 0 and 1 at the crease, 2 is next in. */
	public static InningsState start(int innings, Integer target) {
		return new InningsState(innings, 0, 0, 0, target, 0, 1, 2);
	}

}
