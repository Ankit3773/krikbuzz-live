package com.krikbuzz.realtime;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import jakarta.annotation.PostConstruct;

import org.springframework.stereotype.Component;

import com.krikbuzz.common.config.KrikbuzzProperties;
import com.krikbuzz.match.BallDto;
import com.krikbuzz.match.BallRepository;
import com.krikbuzz.match.Match;
import com.krikbuzz.match.MatchRepository;

import tools.jackson.databind.json.JsonMapper;

/** One MatchHub per match in the database, with its ring filled from the latest stored balls. */
@Component
public class MatchHubRegistry {

	private final Map<String, MatchHub> hubs = new ConcurrentHashMap<>();

	private final MatchRepository matches;

	private final BallRepository balls;

	private final JsonMapper json;

	private final int ringSize;

	public MatchHubRegistry(MatchRepository matches, BallRepository balls, JsonMapper json, KrikbuzzProperties props) {
		this.matches = matches;
		this.balls = balls;
		this.json = json;
		this.ringSize = props.hub().ringSize();
	}

	@PostConstruct
	void init() {
		for (Match m : matches.findAll()) {
			String id = m.getId();
			hubs.put(id, new MatchHub(id, ringSize, json, (since) -> replayFromDb(id, since)));
		}
		reload();
	}

	public Optional<MatchHub> hub(String matchId) {
		return Optional.ofNullable(matchId == null ? null : hubs.get(matchId));
	}

	/** Refills every ring from the database (startup, and tests after they reset the data). */
	public void reload() {
		hubs.values().forEach((hub) -> {
			List<BallDto> latest = new java.util.ArrayList<>(
					balls.findTop1000ByMatchIdOrderBySeqDesc(hub.matchId()).stream().map(BallDto::from).toList());
			Collections.reverse(latest);
			hub.loadRing(latest.size() > ringSize ? latest.subList(latest.size() - ringSize, latest.size()) : latest);
		});
	}

	private List<BallDto> replayFromDb(String matchId, long since) {
		Match match = matches.findById(matchId).orElseThrow();
		long floor = (match.getPrevCycleStartSeq() != null ? match.getPrevCycleStartSeq() : 1) - 1;
		return balls.findByMatchIdAndSeqGreaterThanOrderBySeqAsc(matchId, Math.max(since, floor))
			.stream()
			.map(BallDto::from)
			.toList();
	}

}
