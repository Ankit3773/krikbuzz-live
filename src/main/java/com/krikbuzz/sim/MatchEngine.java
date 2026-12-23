package com.krikbuzz.sim;

import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;

import com.krikbuzz.match.score.ApplyResult;
import com.krikbuzz.match.score.Delivery;
import com.krikbuzz.match.score.InningsState;
import com.krikbuzz.match.score.ScoreCalculator;

/**
 * The match in memory: cycle, innings, score and the planned over. Not thread-safe on purpose: only
 * the single simulator thread touches it, which also keeps deliveries in seq order.
 * Innings 1 → innings 2 (target = innings-1 runs + 1) → next cycle, forever.
 */
public final class MatchEngine {

	private final RandomGenerator rng;

	private int cycle;

	private InningsState state;

	private String lastBowler;

	private List<PlannedDelivery> plan = List.of();

	private int position;

	public MatchEngine(RandomGenerator rng) {
		this.rng = rng;
		startCycle(1);
	}

	/** The next delivery to bowl; plans the following over as soon as this one finishes an over. */
	public PlannedDelivery nextDelivery() {
		PlannedDelivery d = plan.get(position++);
		state = d.result().after();
		if (position == plan.size()) {
			if (d.result().inningsComplete()) {
				endInnings();
			}
			else {
				lastBowler = d.bowler();
				planNewOver();
			}
		}
		return d;
	}

	/**
	 * The over about to be bowled. Right after an over's last delivery is returned this is already the
	 * next over, so commentary can be requested for it before its first ball.
	 */
	public List<PlannedDelivery> currentOverPlan() {
		return List.copyOf(plan);
	}

	/** True when the next delivery is the first of an over. */
	public boolean atOverStart() {
		return position == 0;
	}

	public int cycle() {
		return cycle;
	}

	public InningsState state() {
		return state;
	}

	/**
	 * Restores the exact state after a restart by replaying the current cycle's stored balls (oldest
	 * first) through ScoreCalculator. Mid-over, the same bowler finishes the over.
	 */
	public void rebuild(int storedCycle, List<PlayedBall> balls) {
		cycle = storedCycle;
		state = InningsState.start(1, null);
		lastBowler = null;
		ApplyResult last = null;
		String bowler = null;
		for (PlayedBall b : balls) {
			if (b.innings() != state.innings()) {
				state = InningsState.start(2, state.runs() + 1);
			}
			last = ScoreCalculator.apply(state, new Delivery(b.runsBat(), b.extraType(), b.wicket(), b.wicketKind()));
			state = last.after();
			bowler = b.bowler();
		}
		if (last == null) {
			startCycle(storedCycle);
		}
		else if (last.inningsComplete()) {
			endInnings();
		}
		else if (last.overComplete()) {
			lastBowler = bowler;
			planNewOver();
		}
		else {
			// Mid-over: plan the remaining balls of this over with the same bowler.
			lastBowler = bowler;
			plan = OverPlanner.planOver(cycle, state, bowler, rng);
			position = 0;
		}
	}

	private void startCycle(int newCycle) {
		cycle = newCycle;
		state = InningsState.start(1, null);
		lastBowler = null;
		planNewOver();
	}

	private void endInnings() {
		if (state.innings() == 1) {
			state = InningsState.start(2, state.runs() + 1);
			lastBowler = null;
			planNewOver();
		}
		else {
			startCycle(cycle + 1);
		}
	}

	private void planNewOver() {
		plan = OverPlanner.planOver(cycle, state, pickBowler(), rng);
		position = 0;
	}

	/** One of the 5 bowlers, never the one who bowled the previous over. */
	private String pickBowler() {
		List<String> options = new ArrayList<>(Roster.bowlers(state.innings()));
		options.remove(lastBowler);
		return options.get(rng.nextInt(options.size()));
	}

}
