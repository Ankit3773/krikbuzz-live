package com.krikbuzz.ai;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

import org.springframework.stereotype.Component;

import com.krikbuzz.sim.PlannedDelivery;

/**
 * Where AI lines meet balls. Two threads race: the simulator bowling a delivery and the commentary thread
 * delivering its line. Whoever comes second does the work, decided under one lock:
 * - line first → the ball is stored with the AI line inside it (claim returns it);
 * - ball first → the line arrives later, and offer returns the ball's seq so the caller updates that ball.
 * reset() (on every engine rebuild) bumps a generation, so lines from an old plan are dropped.
 */
@Component
public class CommentaryStore {

	private static final int MAX_ENTRIES = 300;

	private final Map<String, String> ready = bounded();

	private final Map<String, Long> bowled = bounded();

	private long generation;

	public static String key(PlannedDelivery d) {
		return d.cycle() + ":" + d.innings() + ":" + d.result().overIndex() + ":" + d.index();
	}

	/** Simulator thread, while storing ball seq: the AI line if it's already here, otherwise remember the seq. */
	public synchronized Optional<String> claim(String key, long seq) {
		String line = ready.remove(key);
		if (line != null) {
			return Optional.of(line);
		}
		bowled.put(key, seq);
		return Optional.empty();
	}

	/** Commentary thread: null if the line was kept for later (or dropped as stale), else the seq of the ball to update. */
	public synchronized Long offer(long fromGeneration, String key, String line) {
		if (fromGeneration != generation) {
			return null;
		}
		Long seq = bowled.remove(key);
		if (seq == null) {
			ready.put(key, line);
		}
		return seq;
	}

	public synchronized long generation() {
		return generation;
	}

	public synchronized void reset() {
		generation++;
		ready.clear();
		bowled.clear();
	}

	private static <V> Map<String, V> bounded() {
		return new LinkedHashMap<>() {
			@Override
			protected boolean removeEldestEntry(Map.Entry<String, V> eldest) {
				return size() > MAX_ENTRIES;
			}
		};
	}

}
