package com.krikbuzz.prediction;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface PredictionRepository extends JpaRepository<Prediction, Long> {

	List<Prediction> findByMatchIdAndCycleAndInningsAndOverNo(String matchId, int cycle, short innings, short overNo);

	/** Did anyone predict this over? (No predictions means no rank changed, so no leaderboard push.) */
	boolean existsByMatchIdAndCycleAndInningsAndOverNoAndPointsIsNotNull(String matchId, int cycle, short innings,
			short overNo);

}
