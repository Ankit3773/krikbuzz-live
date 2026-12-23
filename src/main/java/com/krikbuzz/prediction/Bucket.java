package com.krikbuzz.prediction;

import java.util.Optional;

/**
 * The three runs buckets for one over, in order. Parsing accepts the hyphen and also the en/em dash
 * the brief's page shows ("0–5"); the stored form always uses a hyphen.
 */
public enum Bucket {

	LOW("0-5"), MID("6-10"), HIGH("11+");

	private final String label;

	Bucket(String label) {
		this.label = label;
	}

	public String label() {
		return label;
	}

	public static Optional<Bucket> parse(String raw) {
		if (raw == null) {
			return Optional.empty();
		}
		String normalised = raw.replace('\u2013', '-').replace('\u2014', '-').replaceAll("\\s+", "");
		for (Bucket b : values()) {
			if (b.label.equals(normalised)) {
				return Optional.of(b);
			}
		}
		return Optional.empty();
	}

	/** Which bucket an over's total runs (bat + extras) falls in. */
	public static Bucket forRuns(int runs) {
		if (runs <= 5) {
			return LOW;
		}
		return runs <= 10 ? MID : HIGH;
	}

	/** 10 for the right bucket, 3 for the one next to it ("the next one"), 0 otherwise. */
	public static int points(Bucket predicted, Bucket actual) {
		int distance = Math.abs(predicted.ordinal() - actual.ordinal());
		return distance == 0 ? 10 : distance == 1 ? 3 : 0;
	}

}
