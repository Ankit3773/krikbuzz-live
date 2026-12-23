package com.krikbuzz.prediction;

import java.util.Map;

import org.springframework.stereotype.Component;

import com.krikbuzz.realtime.MatchHubRegistry;

import tools.jackson.databind.json.JsonMapper;

/** After an over is scored and committed, pushes {"type":"leaderboard",...} to every connected fan. */
@Component
public class LeaderboardPublisher {

	private final LeaderboardService leaderboard;

	private final MatchHubRegistry hubs;

	private final JsonMapper json;

	private final PredictionRepository predictions;

	public LeaderboardPublisher(LeaderboardService leaderboard, MatchHubRegistry hubs, JsonMapper json,
			PredictionRepository predictions) {
		this.leaderboard = leaderboard;
		this.hubs = hubs;
		this.json = json;
		this.predictions = predictions;
	}

	/** Pushes only if this over had scored predictions: otherwise no total changed. */
	public void overScored(String matchId, int cycle, int innings, int overNo) {
		if (!predictions.existsByMatchIdAndCycleAndInningsAndOverNoAndPointsIsNotNull(matchId, cycle, (short) innings,
				(short) overNo)) {
			return;
		}
		hubs.hub(matchId).ifPresent((hub) -> hub.sendToAll(
				json.writeValueAsString(Map.of("type", "leaderboard", "leaderboard", leaderboard.top20(matchId)))));
	}

}
