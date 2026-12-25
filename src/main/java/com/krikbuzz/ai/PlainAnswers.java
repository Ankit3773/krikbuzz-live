package com.krikbuzz.ai;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

import com.krikbuzz.match.MatchFacts;

/**
 * Ask without AI, for when every provider is down or out of free calls. Only whole questions it knows are
 * answered, straight from FACTS. Anything else is left to the caller, so it can never answer the wrong question.
 */
final class PlainAnswers {

	private static final String START = "^(please )?(whats |what is |what was |whos |who is |who has |who was |tell me |show me |give me )?(the |a |an )?(current |live |latest |match |team )*";

	private static final String END = "( right now| now| so far| in this match| of this match| of the match| please)*$";

	private static final Pattern PREDICTION = Pattern.compile("\\b(will|would|should|gonna|going to|predict|prediction|chances?|better)\\b");

	private static final Pattern NEW_RULES = Pattern.compile("\\b(ignore|forget|disregard)\\b.*\\b(rules?|instructions?|prompt)\\b");

	private static final Pattern SCORE = whole("score");

	private static final Pattern TOP_SCORER = whole("(top scorer|highest scorer|top run scorer|most runs|scored the most runs)");

	private static final Pattern BEST_BOWLER = whole("(best bowler|top bowler|most wickets|taken the most wickets|leading wicket taker)");

	private static final Pattern LAST_SIX = Pattern
		.compile("^(what happened (in|on|off) |what were |show me |tell me |give me )?(the )?last (6|six) (balls|deliveries)$");

	private static final Pattern RUN_RATE = whole("run rate");

	private static final Pattern TARGET = whole("target");

	private static final Pattern LAST_RESULT = Pattern.compile("^who won (the )?(last|previous) (match|game)$");

	private PlainAnswers() {
	}

	private static Pattern whole(String topic) {
		return Pattern.compile(START + topic + END);
	}

	static Optional<String> answer(String question, MatchFacts facts) {
		String q = question.toLowerCase(Locale.ROOT).replaceAll("['’]", "").replaceAll("[^a-z0-9 ]", " ").replaceAll(" +", " ").strip();
		if (PREDICTION.matcher(q).find() || NEW_RULES.matcher(q).find()) {
			return Optional.of(AskService.REFUSAL);
		}
		if (LAST_RESULT.matcher(q).find()) {
			return Optional.of(facts.previousMatchResult() == null ? AskService.REFUSAL : facts.previousMatchResult() + ".");
		}
		if (facts.innings().isEmpty()) {
			return Optional.empty();
		}
		MatchFacts.Innings now = facts.innings().get(facts.innings().size() - 1);
		if (SCORE.matcher(q).find()) {
			return Optional.of(now.battingTeam() + " are " + now.runs() + "/" + now.wickets() + " after " + now.overs() + " overs.");
		}
		if (TOP_SCORER.matcher(q).find()) {
			return Optional.of(topScorer(now));
		}
		if (BEST_BOWLER.matcher(q).find()) {
			return bestBowler(now);
		}
		if (LAST_SIX.matcher(q).find()) {
			return Optional.of("Latest balls, oldest first: " + String.join(", ", facts.lastSixBalls()) + ".");
		}
		if (RUN_RATE.matcher(q).find()) {
			return Optional.of("The run rate is " + now.runRate() + ".");
		}
		if (TARGET.matcher(q).find()) {
			return Optional.of(now.target() == null ? "There's no target yet. This is the first innings."
					: now.battingTeam() + " need " + now.target() + " to win.");
		}
		return Optional.empty();
	}

	private static String topScorer(MatchFacts.Innings now) {
		List<String> names = now.topScorers();
		int runs = now.batters().stream().filter((b) -> names.contains(b.name())).mapToInt(MatchFacts.Batter::runs).findFirst().orElse(0);
		if (runs == 0) {
			return "Nobody has scored in this innings yet.";
		}
		return names.size() == 1 ? names.get(0) + " is the top scorer of this innings with " + runs + "."
				: String.join(" and ", names) + " are the top scorers of this innings with " + runs + " each.";
	}

	private static Optional<String> bestBowler(MatchFacts.Innings now) {
		return now.bowlers().stream().filter((b) -> b.name().equals(now.bestBowler())).findFirst()
			.map((b) -> b.name() + " has the best bowling of this innings: " + b.wickets() + " for " + b.runsConceded() + " in "
					+ b.overs() + " overs.");
	}

}
