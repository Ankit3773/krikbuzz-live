package com.krikbuzz.realtime;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.LongFunction;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.ConcurrentWebSocketSessionDecorator;

import com.krikbuzz.match.BallDto;

import tools.jackson.databind.json.JsonMapper;

/**
 * Fan-out for one match: the last N balls in memory (ring buffer), the connected sessions, and ONE lock.
 * Publishing a ball and connecting a session (replay + subscribe) both hold the same lock.
 */
public class MatchHub {

	private static final Logger log = LoggerFactory.getLogger(MatchHub.class);

	private final String matchId;

	private final int ringSize;

	private final JsonMapper json;

	/** Loads balls with seq > the given value from the database, oldest first, already floored to the previous cycle. */
	private final LongFunction<List<BallDto>> dbReplay;

	private final ArrayDeque<BallDto> ring = new ArrayDeque<>();

	private final Map<String, WebSocketSession> sessions = new ConcurrentHashMap<>();

	private final ReentrantLock lock = new ReentrantLock();

	public MatchHub(String matchId, int ringSize, JsonMapper json, LongFunction<List<BallDto>> dbReplay) {
		this.matchId = matchId;
		this.ringSize = ringSize;
		this.json = json;
		this.dbReplay = dbReplay;
	}

	public String matchId() {
		return matchId;
	}

	/** Replaces the ring with the given balls (oldest first). Used at startup and by tests. */
	public void loadRing(List<BallDto> latestOldestFirst) {
		lock.lock();
		try {
			ring.clear();
			for (BallDto b : latestOldestFirst) {
				append(b);
			}
		}
		finally {
			lock.unlock();
		}
	}

	// Same lock ⇒ no ball can fall between "replay done" and "subscribed" ⇒ no gap, no duplicate.

	/** Append the ball to the ring and send it to every connected session. */
	public void publish(BallDto ball) {
		String text = json.writeValueAsString(ball);
		lock.lock();
		try {
			append(ball);
			sessions.values().forEach((s) -> send(s, text));
		}
		finally {
			lock.unlock();
		}
	}

	/**
	 * Replay every ball with seq > since (from the ring when it reaches back that far, otherwise from the
	 * database), then subscribe the session. since == null means live only.
	 */
	public void connect(WebSocketSession raw, Long since) {
		WebSocketSession session = new ConcurrentWebSocketSessionDecorator(raw, 2000, 512 * 1024);
		lock.lock();
		try {
			if (since != null) {
				for (BallDto b : replayAfter(since)) {
					send(session, json.writeValueAsString(b));
				}
			}
			sessions.put(raw.getId(), session);
		}
		finally {
			lock.unlock();
		}
	}

	public void remove(WebSocketSession raw) {
		sessions.remove(raw.getId());
	}

	/** Sends any other message type (chat, leaderboard, commentary, summary) to everyone. */
	public void sendToAll(String text) {
		lock.lock();
		try {
			sessions.values().forEach((s) -> send(s, text));
		}
		finally {
			lock.unlock();
		}
	}

	/**
	 * A late AI line for an already-published ball: swap it into the ring (so replays show it too) and tell
	 * everyone, under the same lock as publish/connect.
	 */
	public void updateCommentary(long seq, String text, String source, String message) {
		lock.lock();
		try {
			ArrayDeque<BallDto> updated = new ArrayDeque<>(ring.size());
			for (BallDto b : ring) {
				updated.addLast(b.seq() == seq ? b.withCommentary(text, source) : b);
			}
			ring.clear();
			ring.addAll(updated);
			sessions.values().forEach((s) -> send(s, message));
		}
		finally {
			lock.unlock();
		}
	}

	public int subscriberCount() {
		return sessions.size();
	}

	private List<BallDto> replayAfter(long since) {
		BallDto oldest = ring.peekFirst();
		if (oldest != null && oldest.seq() <= since + 1) {
			return ring.stream().filter((b) -> b.seq() > since).toList();
		}
		return dbReplay.apply(since);
	}

	private void append(BallDto ball) {
		ring.addLast(ball);
		while (ring.size() > ringSize) {
			ring.removeFirst();
		}
	}

	private void send(WebSocketSession session, String text) {
		try {
			session.sendMessage(new TextMessage(text));
		}
		catch (IOException | RuntimeException e) {
			// A slow or broken client is dropped; it never holds up the others.
			log.debug("Dropping session {}: {}", session.getId(), e.toString());
			sessions.values().removeIf((s) -> s == session);
			try {
				session.close();
			}
			catch (IOException ignored) {
				// already gone
			}
		}
	}

}
