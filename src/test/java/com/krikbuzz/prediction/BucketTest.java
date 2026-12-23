package com.krikbuzz.prediction;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** Buckets, parsing and points without Spring. */
class BucketTest {

	@Test
	void parsesHyphenEnDashEmDashAndSpaces() {
		assertThat(Bucket.parse("0-5")).contains(Bucket.LOW);
		assertThat(Bucket.parse("6-10")).contains(Bucket.MID);
		assertThat(Bucket.parse("11+")).contains(Bucket.HIGH);
		assertThat(Bucket.parse("0\u20135")).contains(Bucket.LOW); // en dash, as on the brief's page
		assertThat(Bucket.parse("6\u201410")).contains(Bucket.MID); // em dash
		assertThat(Bucket.parse(" 6 - 10 ")).contains(Bucket.MID);
	}

	@Test
	void rejectsAnythingElse() {
		assertThat(Bucket.parse("5-10")).isEmpty();
		assertThat(Bucket.parse("11")).isEmpty();
		assertThat(Bucket.parse("")).isEmpty();
		assertThat(Bucket.parse(null)).isEmpty();
	}

	@Test
	void overRunsMapToBucketsAtTheBoundaries() {
		assertThat(Bucket.forRuns(0)).isEqualTo(Bucket.LOW);
		assertThat(Bucket.forRuns(5)).isEqualTo(Bucket.LOW);
		assertThat(Bucket.forRuns(6)).isEqualTo(Bucket.MID);
		assertThat(Bucket.forRuns(10)).isEqualTo(Bucket.MID);
		assertThat(Bucket.forRuns(11)).isEqualTo(Bucket.HIGH);
		assertThat(Bucket.forRuns(36)).isEqualTo(Bucket.HIGH);
	}

	@Test
	void tenForExactThreeForNextOneZeroForTwoApart() {
		assertThat(Bucket.points(Bucket.MID, Bucket.MID)).isEqualTo(10);
		assertThat(Bucket.points(Bucket.LOW, Bucket.MID)).isEqualTo(3);
		assertThat(Bucket.points(Bucket.HIGH, Bucket.MID)).isEqualTo(3);
		assertThat(Bucket.points(Bucket.MID, Bucket.LOW)).isEqualTo(3);
		assertThat(Bucket.points(Bucket.LOW, Bucket.HIGH)).isZero();
		assertThat(Bucket.points(Bucket.HIGH, Bucket.LOW)).isZero();
	}

}
