package com.krikbuzz.support;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.handler.TextWebSocketHandler;

/** A real WebSocket client for tests: records every message with the time it arrived. */
public final class TestSocket implements AutoCloseable {

	public record Received(String text, Instant at) {
	}

	private final BlockingQueue<Received> inbox = new LinkedBlockingQueue<>();

	private WebSocketSession session;

	public static CompletableFuture<WebSocketSession> open(int port, String query, TestSocket into) {
		TextWebSocketHandler handler = new TextWebSocketHandler() {
			@Override
			protected void handleTextMessage(WebSocketSession s, TextMessage message) {
				into.inbox.add(new Received(message.getPayload(), Instant.now()));
			}
		};
		return new StandardWebSocketClient().execute(handler, "ws://localhost:" + port + "/ws?" + query);
	}

	public static TestSocket connect(int port, String query) throws Exception {
		TestSocket socket = new TestSocket();
		socket.session = open(port, query, socket).get(5, TimeUnit.SECONDS);
		return socket;
	}

	/** Waits for exactly n messages, failing if they don't all arrive within the timeout. */
	public List<Received> take(int n, Duration timeout) throws InterruptedException {
		List<Received> out = new ArrayList<>();
		long deadline = System.nanoTime() + timeout.toNanos();
		while (out.size() < n) {
			long left = deadline - System.nanoTime();
			Received r = left > 0 ? inbox.poll(left, TimeUnit.NANOSECONDS) : null;
			if (r == null) {
				throw new AssertionError("Expected " + n + " messages, got " + out.size());
			}
			out.add(r);
		}
		return out;
	}

	/** Skips messages until one contains the given text; fails if none does within the timeout. */
	public String awaitMessageContaining(String text, Duration timeout) throws InterruptedException {
		long deadline = System.nanoTime() + timeout.toNanos();
		while (true) {
			long left = deadline - System.nanoTime();
			Received r = left > 0 ? inbox.poll(left, TimeUnit.NANOSECONDS) : null;
			if (r == null) {
				throw new AssertionError("No message containing " + text);
			}
			if (r.text().contains(text)) {
				return r.text();
			}
		}
	}

	/** True if nothing else arrives within the given time. */
	public boolean quietFor(Duration d) throws InterruptedException {
		return inbox.poll(d.toMillis(), TimeUnit.MILLISECONDS) == null;
	}

	@Override
	public void close() throws Exception {
		if (session != null && session.isOpen()) {
			session.close();
		}
	}

}
