package com.krikbuzz.match;

import java.util.List;

/** Everything "Ask the match" may use, computed from stored balls only. Serialised to JSON as the LLM's only source. */
public record MatchFacts(String match, String teamA, String teamB, int matchNumber, Integer currentInnings,
		List<Innings> innings, List<String> lastSixBalls, String previousMatchResult) {

	public record Innings(int innings, String battingTeam, String bowlingTeam, int runs, int wickets, String overs,
			double runRate, Integer target, int extras, List<Batter> batters, List<Bowler> bowlers,
			List<String> topScorers, String bestBowler) {
	}

	public record Batter(String name, int runs, int balls, int fours, int sixes, boolean out, String howOut) {
	}

	public record Bowler(String name, String overs, int runsConceded, int wickets, double economy) {
	}

}
