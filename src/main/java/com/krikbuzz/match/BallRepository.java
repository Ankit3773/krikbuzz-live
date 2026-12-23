package com.krikbuzz.match;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface BallRepository extends JpaRepository<Ball, Long> {

	/** Replay for a reconnecting fan and GET /balls?since=N: every ball after seq, oldest first. */
	List<Ball> findByMatchIdAndSeqGreaterThanOrderBySeqAsc(String matchId, long seq);

	/** Rebuilding the match state on startup: the current cycle's balls, oldest first. */
	List<Ball> findByMatchIdAndCycleOrderBySeqAsc(String matchId, int cycle);

	/** Filling the hub's ring buffer on startup: newest first, reverse before use. */
	List<Ball> findTop1000ByMatchIdOrderBySeqDesc(String matchId);

	/** Scoring predictions and the over lock: the balls of one over. */
	List<Ball> findByMatchIdAndCycleAndInningsAndOverNoOrderBySeqAsc(String matchId, int cycle, short innings,
			short overNo);

	/** Has this over already started? (Predictions for it are then locked.) */
	boolean existsByMatchIdAndCycleAndInningsAndOverNo(String matchId, int cycle, short innings, short overNo);

	/** The latest ball (current score and innings). */
	Optional<Ball> findTopByMatchIdOrderBySeqDesc(String matchId);

}
