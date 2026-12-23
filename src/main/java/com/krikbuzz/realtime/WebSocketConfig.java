package com.krikbuzz.realtime;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

/** Plain WebSocket (no STOMP, no SockJS) at /ws, open to any origin and without login, as the contract needs. */
@Configuration
@EnableWebSocket
public class WebSocketConfig implements WebSocketConfigurer {

	private final MatchHubRegistry hubs;

	public WebSocketConfig(MatchHubRegistry hubs) {
		this.hubs = hubs;
	}

	@Override
	public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
		registry.addHandler(new MatchSocketHandler(hubs), "/ws")
			.addInterceptors(new MatchHandshakeInterceptor(hubs))
			.setAllowedOriginPatterns("*");
	}

}
