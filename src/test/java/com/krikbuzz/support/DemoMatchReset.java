package com.krikbuzz.support;

import org.springframework.jdbc.core.JdbcTemplate;

/** Puts the shared test database back to "demo match, no balls, predictions or chat" so tests don't depend on run order. */
public final class DemoMatchReset {

	private DemoMatchReset() {
	}

	public static void reset(JdbcTemplate jdbc) {
		jdbc.update("DELETE FROM chat_messages");
		jdbc.update("DELETE FROM predictions");
		jdbc.update("DELETE FROM balls");
		jdbc.update("UPDATE matches SET last_seq = 0, cycle = 1, cycle_start_seq = 1, prev_cycle_start_seq = NULL WHERE id = 'demo'");
	}

}
