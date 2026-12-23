package com.krikbuzz.prediction;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.krikbuzz.match.Ball;
import com.krikbuzz.match.BallRepository;

/** Scores every prediction for an over that just ended. Runs inside BallService's transaction, under the match-row lock. */
@Service
public class PredictionScoring {

	private final PredictionRepository predictions;

	private final BallRepository balls;

	public PredictionScoring(PredictionRepository predictions, BallRepository balls) {
		this.predictions = predictions;
		this.balls = balls;
	}

	@Transactional(propagation = Propagation.MANDATORY)
	public void scoreOver(String matchId, int cycle, short innings, short overNo) {
		List<Ball> over = balls.findByMatchIdAndCycleAndInningsAndOverNoOrderBySeqAsc(matchId, cycle, innings, overNo);
		int runs = over.stream().mapToInt((b) -> b.getRunsBat() + b.getExtras()).sum();
		Bucket actual = Bucket.forRuns(runs);
		for (Prediction p : predictions.findByMatchIdAndCycleAndInningsAndOverNo(matchId, cycle, innings, overNo)) {
			Bucket predicted = Bucket.parse(p.getBucket()).orElseThrow();
			p.setPoints((short) Bucket.points(predicted, actual));
		}
	}

}
