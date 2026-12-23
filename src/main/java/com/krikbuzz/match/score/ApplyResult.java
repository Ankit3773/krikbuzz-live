package com.krikbuzz.match.score;

/**
 * The outcome of applying one delivery. overIndex is the 0-based over the delivery belongs to;
 * ballInOver is the number of legal balls bowled in that over after this delivery.
 */
public record ApplyResult(InningsState after, boolean legal, int overIndex, int ballInOver, boolean overComplete,
		boolean inningsComplete) {
}
