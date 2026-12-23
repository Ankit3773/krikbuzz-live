package com.krikbuzz.match.score;

/** What happened on one delivery, before scoring. runsBat are runs off the bat (0 on extras in this game). */
public record Delivery(int runsBat, ExtraType extraType, boolean wicket, String wicketKind) {

	public boolean legal() {
		return extraType == ExtraType.NONE;
	}

	public int extras() {
		return legal() ? 0 : 1;
	}

}
