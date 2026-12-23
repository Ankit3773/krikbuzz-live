package com.krikbuzz.realtime;

import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

/**
 * TEMPORARY: echoes every text message back, to prove WebSockets work through Nginx on the live link.
 * DELETE ON DAY 2: replaced by MatchSocketHandler and MatchHub.
 */
public class EchoHandler extends TextWebSocketHandler {

	@Override
	protected void handleTextMessage(WebSocketSession session, TextMessage message) throws Exception {
		session.sendMessage(new TextMessage(message.getPayload()));
	}

}
