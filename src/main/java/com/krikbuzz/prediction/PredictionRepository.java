package com.krikbuzz.prediction;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface PredictionRepository extends JpaRepository<Prediction, Long> {

	List<Prediction> findByMatchIdAndCycleAndInningsAndOverNo(String matchId, int cycle, short innings, short overNo);

}
