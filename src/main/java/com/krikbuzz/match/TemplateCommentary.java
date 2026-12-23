package com.krikbuzz.match;

import java.util.List;
import java.util.Map;

import com.krikbuzz.match.score.Delivery;
import com.krikbuzz.match.score.ExtraType;

/**
 * Fallback commentary with no AI: 3 phrasings per outcome, picked by seq so the same ball always gets
 * the same line. Every ball is stored with one of these; AI lines replace them on Day 4 when available.
 */
public final class TemplateCommentary {

	private static final Map<String, List<String>> LINES = Map.of(
			"DOT", List.of("%2$s to %1$s, defended. No run.", "%1$s lets it go through to the keeper. Dot ball.",
					"Tight from %2$s, %1$s can't get it away."),
			"ONE", List.of("%1$s works it into the gap for a single.", "Pushed to the off side, %1$s takes one.",
					"%2$s to %1$s, nudged away for a quick single."),
			"TWO", List.of("%1$s drives into the gap and comes back for two.",
					"Good running, %1$s picks up two.", "Clipped off the pads by %1$s, they run two."),
			"THREE", List.of("%1$s finds the deep, and they hurry back for three.",
					"Misfield in the deep, %1$s gets three.", "%1$s places it well and runs three."),
			"FOUR", List.of("FOUR! %1$s cracks %2$s to the boundary.", "Short and wide, %1$s cuts it for four.",
					"FOUR! Driven past the bowler by %1$s."),
			"SIX", List.of("SIX! %1$s launches %2$s over the rope.", "That's huge! %1$s clears long-on for six.",
					"SIX! %1$s picks the length early and hits it into the stands."),
			"WIDE", List.of("Wide from %2$s, an extra run.", "%2$s strays down the leg side. Wide.",
					"Too wide outside off from %2$s, called wide."),
			"NO_BALL", List.of("No-ball! %2$s oversteps.", "%2$s goes over the line. No-ball, one extra.",
					"No-ball called against %2$s."),
			"WICKET", List.of("OUT! %1$s is %3$s, %2$s strikes.", "Gone! %2$s gets %1$s, %3$s.",
					"WICKET! %1$s has to go, %3$s off %2$s."));

	private TemplateCommentary() {
	}

	public static String line(Delivery d, String batter, String bowler, long seq) {
		List<String> options = LINES.get(key(d));
		String kind = d.wicketKind() == null ? "out" : d.wicketKind();
		return options.get((int) (seq % options.size())).formatted(batter, bowler, kind);
	}

	private static String key(Delivery d) {
		if (d.wicket()) {
			return "WICKET";
		}
		if (d.extraType() == ExtraType.WIDE) {
			return "WIDE";
		}
		if (d.extraType() == ExtraType.NO_BALL) {
			return "NO_BALL";
		}
		return switch (d.runsBat()) {
			case 0 -> "DOT";
			case 1 -> "ONE";
			case 2 -> "TWO";
			case 3 -> "THREE";
			case 4 -> "FOUR";
			default -> "SIX";
		};
	}

}
