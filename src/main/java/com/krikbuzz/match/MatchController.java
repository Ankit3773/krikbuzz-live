package com.krikbuzz.match;

import java.util.List;
import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.krikbuzz.common.error.BadRequestException;
import com.krikbuzz.common.error.NotFoundException;

/** Read endpoints for matches and their balls (public). */
@RestController
public class MatchController {

	public record MatchSummary(String id, String title, String teamA, String teamB, long lastSeq, BallDto.Score score) {
	}

	private final MatchRepository matches;

	private final BallRepository balls;

	public MatchController(MatchRepository matches, BallRepository balls) {
		this.matches = matches;
		this.balls = balls;
	}

	@GetMapping("/api/matches")
	public Map<String, List<MatchSummary>> list() {
		List<MatchSummary> all = matches.findAll().stream().map((m) -> {
			BallDto.Score score = balls.findTopByMatchIdOrderBySeqDesc(m.getId()).map((b) -> BallDto.from(b).score()).orElse(null);
			return new MatchSummary(m.getId(), m.getTitle(), m.getTeamA(), m.getTeamB(), m.getLastSeq(), score);
		}).toList();
		return Map.of("matches", all);
	}

	/** Every ball with seq > since, oldest first, never older than the start of the previous cycle. Missing since = 0. */
	@GetMapping("/api/matches/{id}/balls")
	public Map<String, List<BallDto>> balls(@PathVariable String id, @RequestParam(required = false) String since) {
		Long parsed;
		try {
			parsed = SinceParam.parse(since);
		}
		catch (IllegalArgumentException e) {
			throw new BadRequestException(e.getMessage());
		}
		Match match = matches.findById(id).orElseThrow(() -> new NotFoundException("Match " + id + " not found"));
		long from = Math.max(parsed == null ? 0 : parsed, oldestAllowedSeq(match) - 1);
		List<BallDto> result = balls.findByMatchIdAndSeqGreaterThanOrderBySeqAsc(id, from).stream().map(BallDto::from).toList();
		return Map.of("balls", result);
	}

	/** First seq still served: the start of the previous cycle if there is one, else 1. */
	static long oldestAllowedSeq(Match match) {
		return match.getPrevCycleStartSeq() != null ? match.getPrevCycleStartSeq() : 1;
	}

}
