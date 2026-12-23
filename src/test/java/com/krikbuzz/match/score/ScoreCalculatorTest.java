package com.krikbuzz.match.score;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/**
 * The 15 cases in docs/score-cases.md, one test each, with the expected values exactly as written there.
 * State notation in names: runs/wickets/legalBalls, batters striker,nonStriker,next.
 */
class ScoreCalculatorTest {

	private static final Delivery DOT = new Delivery(0, ExtraType.NONE, false, null);
	private static final Delivery ONE = new Delivery(1, ExtraType.NONE, false, null);
	private static final Delivery FOUR = new Delivery(4, ExtraType.NONE, false, null);
	private static final Delivery SIX = new Delivery(6, ExtraType.NONE, false, null);
	private static final Delivery WIDE = new Delivery(0, ExtraType.WIDE, false, null);
	private static final Delivery NO_BALL = new Delivery(0, ExtraType.NO_BALL, false, null);
	private static final Delivery BOWLED = new Delivery(0, ExtraType.NONE, true, "bowled");

	private static InningsState state(int runs, int wickets, int legalBalls, Integer target, int striker,
			int nonStriker, int next) {
		return new InningsState(1, runs, wickets, legalBalls, target, striker, nonStriker, next);
	}

	private static void expect(ApplyResult r, int runs, int wickets, int legalBalls, int striker, int nonStriker,
			int next, String overs, boolean overComplete, boolean inningsComplete) {
		InningsState a = r.after();
		assertThat(a.runs()).as("runs").isEqualTo(runs);
		assertThat(a.wickets()).as("wickets").isEqualTo(wickets);
		assertThat(a.legalBalls()).as("legal balls").isEqualTo(legalBalls);
		assertThat(a.striker()).as("striker").isEqualTo(striker);
		assertThat(a.nonStriker()).as("non-striker").isEqualTo(nonStriker);
		assertThat(a.nextBatter()).as("next batter").isEqualTo(next);
		assertThat(ScoreCalculator.oversText(a.legalBalls())).as("overs").isEqualTo(overs);
		assertThat(r.overComplete()).as("over complete").isEqualTo(overComplete);
		assertThat(r.inningsComplete()).as("innings complete").isEqualTo(inningsComplete);
	}

	@Test
	void case01_dotBall() {
		expect(ScoreCalculator.apply(state(0, 0, 0, null, 0, 1, 2), DOT), 0, 0, 1, 0, 1, 2, "0.1", false, false);
	}

	@Test
	void case02_singleSwapsStrike() {
		expect(ScoreCalculator.apply(state(0, 0, 0, null, 0, 1, 2), ONE), 1, 0, 1, 1, 0, 2, "0.1", false, false);
	}

	@Test
	void case03_four() {
		expect(ScoreCalculator.apply(state(10, 0, 7, null, 0, 1, 2), FOUR), 14, 0, 8, 0, 1, 2, "1.2", false, false);
	}

	@Test
	void case04_six() {
		expect(ScoreCalculator.apply(state(10, 0, 7, null, 0, 1, 2), SIX), 16, 0, 8, 0, 1, 2, "1.2", false, false);
	}

	@Test
	void case05_wideIsOneExtraNotLegalNoSwap() {
		ApplyResult r = ScoreCalculator.apply(state(10, 0, 7, null, 0, 1, 2), WIDE);
		expect(r, 11, 0, 7, 0, 1, 2, "1.1", false, false);
		assertThat(r.legal()).isFalse();
	}

	@Test
	void case06_noBallIsOneExtraNotLegalNoSwap() {
		ApplyResult r = ScoreCalculator.apply(state(10, 0, 7, null, 0, 1, 2), NO_BALL);
		expect(r, 11, 0, 7, 0, 1, 2, "1.1", false, false);
		assertThat(r.legal()).isFalse();
	}

	@Test
	void case07_wicketBringsNextBatterOnStrike() {
		expect(ScoreCalculator.apply(state(10, 1, 8, null, 0, 1, 3), BOWLED), 10, 2, 9, 3, 1, 4, "1.3", false, false);
	}

	@Test
	void case08_sixthLegalDotEndsOverAndSwapsStrike() {
		ApplyResult r = ScoreCalculator.apply(state(20, 1, 11, null, 0, 1, 3), DOT);
		expect(r, 20, 1, 12, 1, 0, 3, "2.0", true, false);
		assertThat(r.overIndex()).isEqualTo(1);
		assertThat(r.ballInOver()).isEqualTo(6);
	}

	@Test
	void case09_singleOnSixthBallSwapsTwiceSoStrikerKeepsStrike() {
		expect(ScoreCalculator.apply(state(20, 1, 11, null, 0, 1, 3), ONE), 21, 1, 12, 0, 1, 3, "2.0", true, false);
	}

	@Test
	void case10_wideAfterFiveLegalBallsDoesNotEndTheOver() {
		ApplyResult r = ScoreCalculator.apply(state(20, 1, 11, null, 0, 1, 3), WIDE);
		expect(r, 21, 1, 11, 0, 1, 3, "1.5", false, false);
		assertThat(r.overIndex()).isEqualTo(1);
		assertThat(r.ballInOver()).isEqualTo(5);
	}

	@Test
	void case11_oversTextAndRunRate() {
		assertThat(ScoreCalculator.oversText(22)).isEqualTo("3.4");
		assertThat(ScoreCalculator.runRate(45, 22)).isEqualTo(12.27);
		assertThat(ScoreCalculator.runRate(0, 0)).isEqualTo(0.00);
	}

	@Test
	void case12_tenthWicketEndsInnings() {
		expect(ScoreCalculator.apply(state(150, 9, 100, null, 4, 10, 11), BOWLED), 150, 10, 101, 11, 10, 12, "16.5",
				false, true);
	}

	@Test
	void case13_hundredTwentiethLegalBallEndsInnings() {
		expect(ScoreCalculator.apply(state(160, 5, 119, null, 3, 6, 7), DOT), 160, 5, 120, 6, 3, 7, "20.0", true,
				true);
	}

	@Test
	void case14_chaseCompletedMidOver() {
		expect(ScoreCalculator.apply(state(148, 3, 80, 151, 2, 4, 5), FOUR), 152, 3, 81, 2, 4, 5, "13.3", false, true);
	}

	@Test
	void case15_wideCanCompleteTheChase() {
		expect(ScoreCalculator.apply(state(150, 3, 80, 151, 2, 4, 5), WIDE), 151, 3, 80, 2, 4, 5, "13.2", false, true);
	}

}
