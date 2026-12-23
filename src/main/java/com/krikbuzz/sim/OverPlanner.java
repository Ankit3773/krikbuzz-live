package com.krikbuzz.sim;

import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;

import com.krikbuzz.match.score.ApplyResult;
import com.krikbuzz.match.score.Delivery;
import com.krikbuzz.match.score.ExtraType;
import com.krikbuzz.match.score.InningsState;
import com.krikbuzz.match.score.ScoreCalculator;

/**
 * Plans the rest of an over in one go: draws each delivery from the fixed weights and scores it with
 * ScoreCalculator, until 6 legal balls are done or the innings ends. Planning ahead lets AI commentary
 * be written for the whole over in one LLM call.
 */
public final class OverPlanner {

	// Weights per delivery, out of 100 (plan §5): dot 35, one 30, two 8, three 1, four 10, six 5, wide 4, no-ball 2, wicket 5.
	static final int[] WEIGHTS = { 35, 30, 8, 1, 10, 5, 4, 2, 5 };

	private static final String[] WICKET_KINDS = { "bowled", "caught", "lbw" };

	private OverPlanner() {
	}

	public static List<PlannedDelivery> planOver(int cycle, InningsState start, String bowler, RandomGenerator rng) {
		List<PlannedDelivery> over = new ArrayList<>();
		InningsState state = start;
		int index = 0;
		while (true) {
			Delivery d = draw(rng);
			String batter = Roster.batter(state.innings(), state.striker());
			ApplyResult r = ScoreCalculator.apply(state, d);
			over.add(new PlannedDelivery(cycle, state.innings(), index++, d, batter, bowler, r));
			state = r.after();
			if (r.overComplete() || r.inningsComplete()) {
				return over;
			}
		}
	}

	static Delivery draw(RandomGenerator rng) {
		int roll = rng.nextInt(100);
		int outcome = 0;
		for (int cumulative = WEIGHTS[0]; roll >= cumulative; cumulative += WEIGHTS[++outcome]) {
			// walk the cumulative weights until the roll falls inside one
		}
		return switch (outcome) {
			case 0 -> new Delivery(0, ExtraType.NONE, false, null);
			case 1 -> new Delivery(1, ExtraType.NONE, false, null);
			case 2 -> new Delivery(2, ExtraType.NONE, false, null);
			case 3 -> new Delivery(3, ExtraType.NONE, false, null);
			case 4 -> new Delivery(4, ExtraType.NONE, false, null);
			case 5 -> new Delivery(6, ExtraType.NONE, false, null);
			case 6 -> new Delivery(0, ExtraType.WIDE, false, null);
			case 7 -> new Delivery(0, ExtraType.NO_BALL, false, null);
			default -> new Delivery(0, ExtraType.NONE, true, WICKET_KINDS[rng.nextInt(WICKET_KINDS.length)]);
		};
	}

}
