package com.krikbuzz.match;

import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MatchRepository extends JpaRepository<Match, String> {

	/**
	 * SELECT ... FOR UPDATE on the match row. Bowling a ball and placing a prediction both take this
	 * lock, so they run one at a time per match: seq stays gapless and no prediction slips in after
	 * an over's first ball.
	 */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select m from Match m where m.id = :id")
	Optional<Match> findByIdForUpdate(@Param("id") String id);

}
