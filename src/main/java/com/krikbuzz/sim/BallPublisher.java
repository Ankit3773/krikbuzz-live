package com.krikbuzz.sim;

import com.krikbuzz.match.BallDto;

/** Where a committed ball goes next. Today it is only logged; the WebSocket hub implements this next. */
public interface BallPublisher {

	void publish(BallDto ball);

}
