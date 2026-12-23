package com.krikbuzz.realtime;

import org.springframework.stereotype.Component;

import com.krikbuzz.match.BallDto;
import com.krikbuzz.sim.BallPublisher;

/** Sends every committed ball to its match hub, which fans it out to all connected fans. */
@Component
public class HubBallPublisher implements BallPublisher {

	private final MatchHubRegistry hubs;

	public HubBallPublisher(MatchHubRegistry hubs) {
		this.hubs = hubs;
	}

	@Override
	public void publish(BallDto ball) {
		hubs.hub(ball.matchId()).ifPresent((hub) -> hub.publish(ball));
	}

}
