package com.krikbuzz.prediction;

import java.util.List;
import java.util.Map;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.krikbuzz.auth.AuthUser;
import com.krikbuzz.common.error.NotFoundException;
import com.krikbuzz.match.MatchRepository;

@RestController
public class PredictionController {

	/** innings 1–2, over 0–19 (0-based, as in REQUIREMENTS.md), bucket 0-5 / 6-10 / 11+. */
	public record PredictionRequest(@NotNull @Min(1) @Max(2) Integer innings, @NotNull @Min(0) @Max(19) Integer over,
			@NotBlank String bucket) {
	}

	private final PredictionService predictions;

	private final LeaderboardService leaderboard;

	private final MatchRepository matches;

	public PredictionController(PredictionService predictions, LeaderboardService leaderboard, MatchRepository matches) {
		this.predictions = predictions;
		this.leaderboard = leaderboard;
		this.matches = matches;
	}

	@PostMapping("/api/matches/{id}/predictions")
	@ResponseStatus(HttpStatus.CREATED)
	public PredictionService.Placed place(@PathVariable String id, @Valid @RequestBody PredictionRequest req,
			@AuthenticationPrincipal AuthUser user) {
		return predictions.place(user.id(), id, req.innings(), req.over(), req.bucket());
	}

	@GetMapping("/api/matches/{id}/leaderboard")
	public Map<String, List<LeaderboardService.Entry>> leaderboard(@PathVariable String id) {
		if (!matches.existsById(id)) {
			throw new NotFoundException("Match " + id + " not found");
		}
		return Map.of("leaderboard", leaderboard.top20(id));
	}

}
