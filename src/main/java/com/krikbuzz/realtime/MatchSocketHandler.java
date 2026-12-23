package com.krikbuzz.realtime;

import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

/** /ws: connect → replay + subscribe through the hub; close → unsubscribe. Messages from clients are ignored. */
public class MatchSocketHandler extends TextWebSocketHandler {

	private final MatchHubRegistry hubs;

	public MatchSocketHandler(MatchHubRegistry hubs) {
		this.hubs = hubs;
	}

	@Override
	public void afterConnectionEstablished(WebSocketSession session) {
		String matchId = (String) session.getAttributes().get(MatchHandshakeInterceptor.MATCH_ID);
		Long since = (Long) session.getAttributes().get(MatchHandshakeInterceptor.SINCE);
		hubs.hub(matchId).ifPresent((hub) -> hub.connect(session, since));
	}

	@Override
	protected void handleTextMessage(WebSocketSession session, TextMessage message) {
		// Clients only listen in this version.
	}

	@Override
	public void handleTransportError(WebSocketSession session, Throwable exception) {
		unsubscribe(session);
	}

	@Override
	public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
		unsubscribe(session);
	}

	private void unsubscribe(WebSocketSession session) {
		String matchId = (String) session.getAttributes().get(MatchHandshakeInterceptor.MATCH_ID);
		hubs.hub(matchId).ifPresent((hub) -> hub.remove(session));
	}

}
