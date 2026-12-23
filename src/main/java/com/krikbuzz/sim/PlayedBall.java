package com.krikbuzz.sim;

import com.krikbuzz.match.score.ExtraType;

/** A delivery that was already stored, as needed to rebuild the engine on startup (mapped from the Ball entity). */
public record PlayedBall(int innings, int runsBat, ExtraType extraType, boolean wicket, String wicketKind,
		String bowler) {
}
