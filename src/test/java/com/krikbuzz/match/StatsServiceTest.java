package com.krikbuzz.match;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

/** Facts from a hand-built innings, worked out by hand in the comments. */
class StatsServiceTest {

	// innings, over, ball, legal, batter, bowler, runsBat, extras, extraType, wicket, kind, teamRuns, wickets, legalBalls
	private final List<Ball> innings1 = List.of(
			ball(1, 0, 1, true, "A1", "B1", 4, 0, null, false, null, 4, 0, 1),
			ball(1, 0, 2, false, "A1", "B1", 0, 1, "WIDE", false, null, 5, 0, 1),
			ball(1, 0, 2, true, "A1", "B1", 6, 0, null, false, null, 11, 0, 2),
			ball(1, 0, 3, true, "A1", "B1", 0, 0, null, true, "BOWLED", 11, 1, 3),
			ball(1, 0, 4, true, "A2", "B1", 1, 0, null, false, null, 12, 1, 4),
			ball(1, 0, 5, true, "A2", "B1", 0, 0, null, false, null, 12, 1, 5),
			ball(1, 0, 6, true, "A2", "B1", 4, 0, null, false, null, 16, 1, 6),
			ball(1, 1, 1, true, "A2", "B2", 6, 0, null, false, null, 22, 1, 7),
			ball(1, 1, 2, true, "A2", "B2", 0, 0, null, true, "CAUGHT", 22, 2, 8));

	@Test
	void battingBowlingAndTeamTotals() {
		MatchFacts f = StatsService.compute("India vs Australia", "India", "Australia", 1, innings1, List.of());
		MatchFacts.Innings inn = f.innings().get(0);

		assertThat(inn.battingTeam()).isEqualTo("India");
		assertThat(inn.runs()).isEqualTo(22);
		assertThat(inn.wickets()).isEqualTo(2);
		assertThat(inn.overs()).isEqualTo("1.2");
		assertThat(inn.extras()).isEqualTo(1);
		// A1: 4 + 6 = 10 off 3 balls (the wide doesn't count as faced), bowled
		assertThat(inn.batters().get(0)).isEqualTo(new MatchFacts.Batter("A1", 10, 3, 1, 1, true, "bowled b B1"));
		// A2: 1 + 0 + 4 + 6 + 0 = 11 off 5 balls (0.4, 0.5, 0.6, 1.1 and the wicket ball 1.2), caught
		assertThat(inn.batters().get(1)).isEqualTo(new MatchFacts.Batter("A2", 11, 5, 1, 1, true, "caught b B2"));
		assertThat(inn.topScorers()).containsExactly("A2");
		// B1: 6 legal balls, 4+1+6+0+1+0+4 = 16 conceded, 1 wicket → economy 16.00
		assertThat(inn.bowlers().get(0)).isEqualTo(new MatchFacts.Bowler("B1", "1.0", 16, 1, 16.0));
		// B2: 2 legal balls, 6 conceded, 1 wicket → 6 * 6 / 2 = 18.00
		assertThat(inn.bowlers().get(1)).isEqualTo(new MatchFacts.Bowler("B2", "0.2", 6, 1, 18.0));
		// Both have 1 wicket: fewer runs conceded wins
		assertThat(inn.bestBowler()).isEqualTo("B2");
	}

	@Test
	void lastSixBallsAndCurrentInnings() {
		MatchFacts f = StatsService.compute("t", "India", "Australia", 1, innings1, List.of());

		assertThat(f.currentInnings()).isEqualTo(1);
		assertThat(f.lastSixBalls()).hasSize(6).last().isEqualTo("1.2 WICKET");
		assertThat(f.previousMatchResult()).isNull();
	}

	@Test
	void tiedTopScorersAreAllListed() {
		List<Ball> tied = List.of(
				ball(1, 0, 1, true, "A1", "B1", 4, 0, null, false, null, 4, 0, 1),
				ball(1, 0, 2, true, "A2", "B1", 4, 0, null, false, null, 8, 0, 2));

		assertThat(StatsService.compute("t", "X", "Y", 1, tied, List.of()).innings().get(0).topScorers())
			.containsExactly("A1", "A2");
	}

	@Test
	void previousMatchResultChaseWon() {
		List<Ball> previous = List.of(
				ball(1, 19, 6, true, "A1", "B1", 0, 0, null, false, null, 150, 6, 120),
				ball(2, 18, 3, true, "B5", "A9", 4, 0, null, false, null, 151, 4, 111));

		MatchFacts f = StatsService.compute("t", "India", "Australia", 2, List.of(), previous);

		assertThat(f.previousMatchResult()).isEqualTo("Australia won by 6 wickets");
		assertThat(f.currentInnings()).isNull();
	}

	private static Ball ball(int innings, int over, int inOver, boolean legal, String batter, String bowler, int runsBat,
			int extras, String extraType, boolean wicket, String kind, int teamRuns, int teamWickets, int legalBalls) {
		Ball b = new Ball();
		b.setInnings((short) innings);
		b.setOverNo((short) over);
		b.setBallInOver((short) inOver);
		b.setLegal(legal);
		b.setBatter(batter);
		b.setBowler(bowler);
		b.setRunsBat((short) runsBat);
		b.setExtras((short) extras);
		b.setExtraType(extraType);
		b.setWicket(wicket);
		b.setWicketKind(kind);
		b.setTeamRuns(teamRuns);
		b.setTeamWickets((short) teamWickets);
		b.setLegalBalls((short) legalBalls);
		return b;
	}

}
