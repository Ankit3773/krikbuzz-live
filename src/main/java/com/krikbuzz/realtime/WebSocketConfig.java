package com.krikbuzz.realtime;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

/** Registers the plain (no STOMP, no SockJS) WebSocket endpoint at /ws, open to any origin. */
@Configuration
@EnableWebSocket
public class WebSocketConfig implements WebSocketConfigurer {

	@Override
	public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
		// TEMPORARY handler until Day 2 (MatchSocketHandler).
		registry.addHandler(new EchoHandler(), "/ws").setAllowedOriginPatterns("*");
	}

}
