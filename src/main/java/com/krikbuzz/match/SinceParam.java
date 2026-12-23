package com.krikbuzz.match;

/** Parses the "since" query parameter: missing → null; a whole number ≥ 0 → that number; anything else → invalid. */
public final class SinceParam {

	private SinceParam() {
	}

	/** @throws IllegalArgumentException if present but not a non-negative whole number */
	public static Long parse(String raw) {
		if (raw == null || raw.isBlank()) {
			return null;
		}
		long value;
		try {
			value = Long.parseLong(raw.trim());
		}
		catch (NumberFormatException e) {
			throw new IllegalArgumentException("since must be a whole number >= 0");
		}
		if (value < 0) {
			throw new IllegalArgumentException("since must be a whole number >= 0");
		}
		return value;
	}

}
