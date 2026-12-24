package com.krikbuzz.chat;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import com.krikbuzz.auth.User;
import com.krikbuzz.auth.UserRepository;
import com.krikbuzz.common.SlidingWindowRateLimiter;
import com.krikbuzz.common.error.BadRequestException;
import com.krikbuzz.common.error.NotFoundException;
import com.krikbuzz.common.error.TooManyRequestsException;
import com.krikbuzz.common.error.UnprocessableException;
import com.krikbuzz.match.MatchRepository;
import com.krikbuzz.realtime.MatchHubRegistry;

import tools.jackson.databind.json.JsonMapper;

/**
 * Posting runs in this order: validate → rate limit → moderate → save → broadcast. Rate limiting comes before
 * moderation, so spam can't burn the LLM quota and the 6th fast message is refused even if moderation is slow.
 */
@Service
public class ChatService {

	public record ChatMessageDto(long id, String userName, String text, Instant ts) {
	}

	static final int MAX_LENGTH = 280;

	private final JdbcTemplate jdbc;

	private final MatchRepository matches;

	private final UserRepository users;

	private final ModerationService moderation;

	private final MatchHubRegistry hubs;

	private final JsonMapper json;

	private final Clock clock;

	private final SlidingWindowRateLimiter limiter;

	public ChatService(JdbcTemplate jdbc, MatchRepository matches, UserRepository users, ModerationService moderation,
			MatchHubRegistry hubs, JsonMapper json, Clock clock) {
		this.jdbc = jdbc;
		this.matches = matches;
		this.users = users;
		this.moderation = moderation;
		this.hubs = hubs;
		this.json = json;
		this.clock = clock;
		this.limiter = new SlidingWindowRateLimiter(clock, 5, Duration.ofSeconds(10));
	}

	public ChatMessageDto post(long userId, String matchId, String rawText) {
		if (!matches.existsById(matchId)) {
			throw new NotFoundException("Match " + matchId + " not found");
		}
		String text = rawText == null ? "" : rawText.strip();
		if (text.isEmpty() || text.length() > MAX_LENGTH) {
			throw new BadRequestException("Message must be 1 to " + MAX_LENGTH + " characters");
		}
		if (text.indexOf('\0') >= 0) { // Postgres can't store a null character in text
			throw new BadRequestException("Message contains a character that isn't allowed");
		}
		SlidingWindowRateLimiter.Decision d = limiter.tryAcquire("chat:" + userId);
		if (!d.allowed()) {
			throw new TooManyRequestsException("Slow down: 5 messages per 10 seconds", d.retryAfterSeconds());
		}
		String userName = users.findById(userId).map(User::getName).orElseThrow(() -> new NotFoundException("User not found"));
		Instant now = clock.instant();

		if (moderation.check(text) == ModerationService.Verdict.BLOCK) {
			insert(matchId, userId, text, "BLOCKED", now);
			throw new UnprocessableException("Message blocked by moderation");
		}
		long id = insert(matchId, userId, text, "VISIBLE", now);
		ChatMessageDto dto = new ChatMessageDto(id, userName, text, now);

		Map<String, Object> message = new LinkedHashMap<>();
		message.put("type", "chat");
		message.put("id", dto.id());
		message.put("userName", dto.userName());
		message.put("text", dto.text());
		message.put("ts", dto.ts().toString());
		String payload = json.writeValueAsString(message);
		hubs.hub(matchId).ifPresent((hub) -> hub.sendToAll(payload));
		return dto;
	}

	/** Latest visible messages, returned oldest first. */
	public List<ChatMessageDto> recent(String matchId, int limit) {
		if (!matches.existsById(matchId)) {
			throw new NotFoundException("Match " + matchId + " not found");
		}
		int n = Math.max(1, Math.min(100, limit));
		List<ChatMessageDto> newestFirst = new ArrayList<>(jdbc.query("""
				SELECT c.id, u.name, c.text, c.created_at
				FROM chat_messages c JOIN users u ON u.id = c.user_id
				WHERE c.match_id = ? AND c.status = 'VISIBLE'
				ORDER BY c.id DESC
				LIMIT ?
				""", (rs, i) -> new ChatMessageDto(rs.getLong(1), rs.getString(2), rs.getString(3),
				rs.getTimestamp(4).toInstant()), matchId, n));
		Collections.reverse(newestFirst);
		return newestFirst;
	}

	private long insert(String matchId, long userId, String text, String status, Instant at) {
		return jdbc.queryForObject(
				"INSERT INTO chat_messages (match_id, user_id, text, status, created_at) VALUES (?, ?, ?, ?, ?) RETURNING id",
				Long.class, matchId, userId, text, status, Timestamp.from(at));
	}

}
