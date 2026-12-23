package com.krikbuzz.match;

import java.util.Map;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.krikbuzz.common.error.NotFoundException;
import com.krikbuzz.sim.SimulatorRunner;

/** Admin only (see SecurityConfig): bowl 1–30 balls now, through the same simulator thread as the schedule. */
@RestController
public class SimulateController {

	public record SimulateRequest(@Min(1) @Max(30) Integer balls) {
	}

	private final SimulatorRunner runner;

	public SimulateController(SimulatorRunner runner) {
		this.runner = runner;
	}

	@PostMapping("/api/matches/{id}/simulate")
	public Map<String, Object> simulate(@PathVariable String id, @Valid @RequestBody(required = false) SimulateRequest body)
			throws Exception {
		if (!SimulatorRunner.MATCH_ID.equals(id)) {
			throw new NotFoundException("Match " + id + " not found");
		}
		int n = body == null || body.balls() == null ? 1 : body.balls();
		BallDto last = runner.bowlNow(n);
		return Map.of("bowled", n, "lastSeq", last.seq());
	}

}
