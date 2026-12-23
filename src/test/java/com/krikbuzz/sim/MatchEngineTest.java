package com.krikbuzz.sim;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;
import java.util.random.RandomGeneratorFactory;

import org.junit.jupiter.api.Test;

import com.krikbuzz.match.score.Delivery;
import com.krikbuzz.match.score.ExtraType;

/** Simulator rules with seeded randomness, so every run is repeatable. */
class MatchEngineTest {

	private static RandomGenerator seeded(long seed) {
		return RandomGeneratorFactory.of("L64X128MixRandom").create(seed);
	}

	private static List<PlannedDelivery> playUntilCycle(long seed, int stopAtCycle) {
		MatchEngine engine = new MatchEngine(seeded(seed));
		List<PlannedDelivery> played = new ArrayList<>();
		while (engine.cycle() < stopAtCycle) {
			played.add(engine.nextDelivery());
		}
		return played;
	}

	@Test
	void drawsFollowTheWeightsWithinTwoPoints() {
		RandomGenerator rng = seeded(42);
		int[] counts = new int[9];
		for (int i = 0; i < 10_000; i++) {
			counts[outcome(OverPlanner.draw(rng))]++;
		}
		for (int k = 0; k < 9; k++) {
			assertThat(counts[k] / 100.0).as("outcome %d", k)
				.isBetween(OverPlanner.WEIGHTS[k] - 2.0, OverPlanner.WEIGHTS[k] + 2.0);
		}
	}

	@Test
	void noOverHasMoreThanSixLegalBallsAndOneBowlerBowlsEachOver() {
		List<PlannedDelivery> played = playUntilCycle(7, 4);
		int legal = 0;
		PlannedDelivery prev = null;
		for (PlannedDelivery d : played) {
			boolean sameOver = prev != null && prev.cycle() == d.cycle() && prev.innings() == d.innings()
					&& prev.result().overIndex() == d.result().overIndex();
			legal = sameOver ? legal : 0;
			if (sameOver) {
				assertThat(d.bowler()).isEqualTo(prev.bowler());
			}
			legal += d.result().legal() ? 1 : 0;
			assertThat(legal).isLessThanOrEqualTo(6);
			prev = d;
		}
	}

	@Test
	void noBowlerBowlsTwoOversInARow() {
		List<PlannedDelivery> played = playUntilCycle(7, 4);
		for (int i = 1; i < played.size(); i++) {
			PlannedDelivery a = played.get(i - 1);
			PlannedDelivery b = played.get(i);
			boolean nextOverSameInnings = a.cycle() == b.cycle() && a.innings() == b.innings()
					&& b.result().overIndex() == a.result().overIndex() + 1;
			if (nextOverSameInnings) {
				assertThat(b.bowler()).isNotEqualTo(a.bowler());
			}
		}
	}

	@Test
	void secondInningsChasesFirstInningsRunsPlusOne() {
		List<PlannedDelivery> played = playUntilCycle(11, 2);
		int firstInningsRuns = played.stream()
			.filter((d) -> d.innings() == 1)
			.reduce((x, y) -> y)
			.orElseThrow()
			.result()
			.after()
			.runs();
		PlannedDelivery firstOfSecond = played.stream().filter((d) -> d.innings() == 2).findFirst().orElseThrow();

		assertThat(firstOfSecond.result().after().target()).isEqualTo(firstInningsRuns + 1);
	}

	@Test
	void secondInningsCompletingStartsTheNextCycle() {
		MatchEngine engine = new MatchEngine(seeded(5));
		PlannedDelivery d;
		do {
			d = engine.nextDelivery();
		}
		while (!(d.innings() == 2 && d.result().inningsComplete()));

		assertThat(engine.cycle()).isEqualTo(2);
		assertThat(engine.state().innings()).isEqualTo(1);
		assertThat(engine.state().runs()).isZero();
		assertThat(engine.atOverStart()).isTrue();
	}

	@Test
	void rebuildFromStoredBallsGivesTheSameStateAsLivePlay() {
		long seed = 99;
		List<PlannedDelivery> history = playUntilCycle(seed, 3);
		for (int n = 1; n < history.size(); n += 7) {
			MatchEngine live = new MatchEngine(seeded(seed));
			for (int i = 0; i < n; i++) {
				live.nextDelivery();
			}
			List<PlayedBall> stored = new ArrayList<>();
			for (PlannedDelivery p : history.subList(0, n)) {
				if (p.cycle() == live.cycle()) {
					stored.add(new PlayedBall(p.innings(), p.delivery().runsBat(), p.delivery().extraType(),
							p.delivery().wicket(), p.delivery().wicketKind(), p.bowler()));
				}
			}

			MatchEngine restarted = new MatchEngine(seeded(1));
			restarted.rebuild(live.cycle(), stored);

			assertThat(restarted.cycle()).as("cycle after %d balls", n).isEqualTo(live.cycle());
			assertThat(restarted.state()).as("state after %d balls", n).isEqualTo(live.state());
			if (!live.atOverStart()) {
				assertThat(restarted.currentOverPlan().get(0).bowler()).as("bowler finishing the over after %d balls", n)
					.isEqualTo(history.get(n - 1).bowler());
			}
		}
	}

	private static int outcome(Delivery d) {
		if (d.wicket()) {
			return 8;
		}
		if (d.extraType() == ExtraType.WIDE) {
			return 6;
		}
		if (d.extraType() == ExtraType.NO_BALL) {
			return 7;
		}
		return switch (d.runsBat()) {
			case 0 -> 0;
			case 1 -> 1;
			case 2 -> 2;
			case 3 -> 3;
			case 4 -> 4;
			default -> 5;
		};
	}

}
