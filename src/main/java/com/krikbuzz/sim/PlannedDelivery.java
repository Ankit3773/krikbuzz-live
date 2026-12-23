package com.krikbuzz.sim;

import com.krikbuzz.match.score.ApplyResult;
import com.krikbuzz.match.score.Delivery;

/**
 * One delivery of a planned over, already scored. index is its position in the over (0-based, counting
 * wides and no-balls), so AI commentary written for the over can be matched back to it.
 */
public record PlannedDelivery(int cycle, int innings, int index, Delivery delivery, String batter, String bowler,
		ApplyResult result) {
}
