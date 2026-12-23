package com.krikbuzz.realtime;

import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.util.MultiValueMap;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;
import org.springframework.web.util.UriComponentsBuilder;

import com.krikbuzz.match.SinceParam;

/** Checks /ws?matchId=..&since=.. before the upgrade: unknown match → 404, bad since → 400. */
public class MatchHandshakeInterceptor implements HandshakeInterceptor {

	static final String MATCH_ID = "matchId";

	static final String SINCE = "since";

	private final MatchHubRegistry hubs;

	public MatchHandshakeInterceptor(MatchHubRegistry hubs) {
		this.hubs = hubs;
	}

	@Override
	public boolean beforeHandshake(ServerHttpRequest request, ServerHttpResponse response, WebSocketHandler handler,
			Map<String, Object> attributes) {
		MultiValueMap<String, String> query = UriComponentsBuilder.fromUri(request.getURI()).build().getQueryParams();
		String matchId = query.getFirst(MATCH_ID);
		if (hubs.hub(matchId).isEmpty()) {
			response.setStatusCode(HttpStatus.NOT_FOUND);
			return false;
		}
		Long since;
		try {
			since = SinceParam.parse(query.getFirst(SINCE));
		}
		catch (IllegalArgumentException e) {
			response.setStatusCode(HttpStatus.BAD_REQUEST);
			return false;
		}
		attributes.put(MATCH_ID, matchId);
		if (since != null) {
			attributes.put(SINCE, since);
		}
		return true;
	}

	@Override
	public void afterHandshake(ServerHttpRequest request, ServerHttpResponse response, WebSocketHandler handler,
			Exception exception) {
		// nothing to do
	}

}
