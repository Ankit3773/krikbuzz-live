package com.krikbuzz.prediction;

import java.time.Clock;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.krikbuzz.common.error.BadRequestException;
import com.krikbuzz.common.error.ConflictException;
import com.krikbuzz.common.error.NotFoundException;
import com.krikbuzz.match.BallRepository;
import com.krikbuzz.match.Match;
import com.krikbuzz.match.MatchProgress;
import com.krikbuzz.match.MatchRepository;

/** Places a prediction for an over that hasn't started yet. */
@Service
public class PredictionService {

	public record Placed(long id, int innings, int over, String bucket, String status) {
	}

	private final MatchRepository matches;

	private final BallRepository balls;

	private final PredictionRepository predictions;

	private final Clock clock;

	public PredictionService(MatchRepository matches, BallRepository balls, PredictionRepository predictions, Clock clock) {
		this.matches = matches;
		this.balls = balls;
		this.predictions = predictions;
		this.clock = clock;
	}

	/**
	 * Takes the SAME match-row lock as bowling a ball, so the check "this over has no ball yet" and the insert
	 * can't be split by the over's first ball. The unique constraint stops a second prediction for the same over.
	 */
	@Transactional
	public Placed place(long userId, String matchId, int innings, int over, String rawBucket) {
		Bucket bucket = Bucket.parse(rawBucket)
			.orElseThrow(() -> new BadRequestException("bucket must be 0-5, 6-10 or 11+"));
		Match match = matches.findByIdForUpdate(matchId)
			.orElseThrow(() -> new NotFoundException("Match " + matchId + " not found"));
		MatchProgress.Current now = MatchProgress.current(match, balls.findTopByMatchIdOrderBySeqDesc(matchId));

		if (innings != now.innings()) {
			throw new ConflictException("Not the current innings: innings " + now.innings() + " is being played");
		}
		if (balls.existsByMatchIdAndCycleAndInningsAndOverNo(matchId, now.cycle(), (short) innings, (short) over)) {
			throw new ConflictException("Over " + (over + 1) + " has already started, so predictions for it are locked");
		}
		try {
			Prediction saved = predictions.saveAndFlush(
					new Prediction(userId, matchId, now.cycle(), (short) innings, (short) over, bucket.label(), clock.instant()));
			return new Placed(saved.getId(), innings, over, bucket.label(), "OPEN");
		}
		catch (DataIntegrityViolationException e) {
			throw new ConflictException("You already predicted this over");
		}
	}

}
