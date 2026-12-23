package com.krikbuzz.realtime;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import com.krikbuzz.TestcontainersConfiguration;

/** TEMPORARY (with EchoHandler, deleted on Day 2): a real WebSocket client connects to /ws and gets its message back. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class EchoWebSocketTest {

	@Value("${local.server.port}")
	int port;

	@Test
	void echoesTextMessages() throws Exception {
		BlockingQueue<String> received = new LinkedBlockingQueue<>();
		TextWebSocketHandler handler = new TextWebSocketHandler() {
			@Override
			protected void handleTextMessage(WebSocketSession session, TextMessage message) {
				received.add(message.getPayload());
			}
		};

		WebSocketSession session = new StandardWebSocketClient()
			.execute(handler, "ws://localhost:" + port + "/ws")
			.get(5, TimeUnit.SECONDS);
		try {
			session.sendMessage(new TextMessage("ping"));
			assertThat(received.poll(5, TimeUnit.SECONDS)).isEqualTo("ping");
		}
		finally {
			session.close();
		}
	}

}
