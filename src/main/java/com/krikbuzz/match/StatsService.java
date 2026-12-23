package com.krikbuzz.match;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.krikbuzz.common.error.NotFoundException;
import com.krikbuzz.match.score.ScoreCalculator;

/** Match facts from stored balls, with no AI: the ground truth that Ask answers from. */
@Service
public class StatsService {

	private final MatchRepository matches;

	private final BallRepository balls;

	public StatsService(MatchRepository matches, BallRepository balls) {
		this.matches = matches;
		this.balls = balls;
	}

	@Transactional(readOnly = true)
	public MatchFacts factsFor(String matchId) {
		Match m = matches.findById(matchId).orElseThrow(() -> new NotFoundException("Match " + matchId + " not found"));
		List<Ball> current = balls.findByMatchIdAndCycleOrderBySeqAsc(matchId, m.getCycle());
		List<Ball> previous = m.getCycle() > 1 ? balls.findByMatchIdAndCycleOrderBySeqAsc(matchId, m.getCycle() - 1) : List.of();
		return compute(m.getTitle(), m.getTeamA(), m.getTeamB(), m.getCycle(), current, previous);
	}

	/** Pure function of the balls (oldest first), so it's unit-tested without a database. */
	public static MatchFacts compute(String title, String teamA, String teamB, int cycle, List<Ball> current,
			List<Ball> previous) {
		List<MatchFacts.Innings> innings = new ArrayList<>();
		for (int i = 1; i <= 2; i++) {
			int inn = i;
			List<Ball> of = current.stream().filter((b) -> b.getInnings() == inn).toList();
			if (!of.isEmpty()) {
				innings.add(innings(inn, inn == 1 ? teamA : teamB, inn == 1 ? teamB : teamA, of));
			}
		}
		Integer currentInnings = current.isEmpty() ? null : (int) current.get(current.size() - 1).getInnings();
		List<String> lastSix = current.subList(Math.max(0, current.size() - 6), current.size()).stream()
			.map((b) -> b.getOverNo() + "." + b.getBallInOver() + " " + outcome(b))
			.toList();
		return new MatchFacts(title, teamA, teamB, cycle, currentInnings, innings, lastSix, result(teamA, teamB, previous));
	}

	private static MatchFacts.Innings innings(int number, String batting, String bowling, List<Ball> balls) {
		Map<String, int[]> bat = new LinkedHashMap<>(); // runs, balls, 4s, 6s
		Map<String, String> howOut = new LinkedHashMap<>();
		Map<String, int[]> bowl = new LinkedHashMap<>(); // legal balls, runs, wickets
		int extras = 0;
		for (Ball b : balls) {
			int[] s = bat.computeIfAbsent(b.getBatter(), (k) -> new int[4]);
			if (!"WIDE".equals(b.getExtraType())) {
				s[1]++;
			}
			s[0] += b.getRunsBat();
			if (b.getRunsBat() == 4) {
				s[2]++;
			}
			if (b.getRunsBat() == 6) {
				s[3]++;
			}
			if (b.isWicket()) {
				howOut.put(b.getBatter(), (b.getWicketKind() == null ? "out" : b.getWicketKind().toLowerCase()) + " b " + b.getBowler());
			}
			int[] w = bowl.computeIfAbsent(b.getBowler(), (k) -> new int[3]);
			if (b.isLegal()) {
				w[0]++;
			}
			w[1] += b.getRunsBat() + b.getExtras();
			if (b.isWicket()) {
				w[2]++;
			}
			extras += b.getExtras();
		}
		List<MatchFacts.Batter> batters = new ArrayList<>();
		bat.forEach((name, s) -> batters.add(new MatchFacts.Batter(name, s[0], s[1], s[2], s[3], howOut.containsKey(name),
				howOut.getOrDefault(name, "not out"))));
		List<MatchFacts.Bowler> bowlers = new ArrayList<>();
		bowl.forEach((name, w) -> bowlers.add(new MatchFacts.Bowler(name, ScoreCalculator.oversText(w[0]), w[1], w[2],
				w[0] == 0 ? 0.0 : BigDecimal.valueOf(w[1] * 6.0 / w[0]).setScale(2, RoundingMode.HALF_UP).doubleValue())));

		int top = batters.stream().mapToInt(MatchFacts.Batter::runs).max().orElse(0);
		List<String> topScorers = batters.stream().filter((b) -> b.runs() == top).map(MatchFacts.Batter::name).toList();
		String best = bowlers.stream()
			.min(Comparator.comparingInt(MatchFacts.Bowler::wickets).reversed()
				.thenComparingInt(MatchFacts.Bowler::runsConceded))
			.map(MatchFacts.Bowler::name)
			.orElse(null);

		Ball last = balls.get(balls.size() - 1);
		return new MatchFacts.Innings(number, batting, bowling, last.getTeamRuns(), last.getTeamWickets(),
				ScoreCalculator.oversText(last.getLegalBalls()), ScoreCalculator.runRate(last.getTeamRuns(), last.getLegalBalls()),
				last.getTarget(), extras, batters, bowlers, topScorers, best);
	}

	static String outcome(Ball b) {
		if (b.isWicket()) {
			return "WICKET";
		}
		String extra = b.getExtraType() == null ? "" : ("WIDE".equals(b.getExtraType()) ? "wide" : "no ball");
		int runs = b.getRunsBat() + b.getExtras();
		return extra.isEmpty() ? runs + " run" + (runs == 1 ? "" : "s") : extra + " (" + runs + ")";
	}

	/** The finished previous match, e.g. "India won by 12 runs"; null if there's none. */
	private static String result(String teamA, String teamB, List<Ball> previous) {
		Ball firstEnd = null;
		Ball secondEnd = null;
		for (Ball b : previous) {
			if (b.getInnings() == 1) {
				firstEnd = b;
			}
			else {
				secondEnd = b;
			}
		}
		if (firstEnd == null || secondEnd == null) {
			return null;
		}
		int r1 = firstEnd.getTeamRuns();
		int r2 = secondEnd.getTeamRuns();
		if (r2 > r1) {
			return teamB + " won by " + (ScoreCalculator.MAX_WICKETS - secondEnd.getTeamWickets()) + " wickets";
		}
		return r1 > r2 ? teamA + " won by " + (r1 - r2) + " runs" : "Match tied";
	}

}
