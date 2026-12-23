package com.krikbuzz.ai;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Set;

import org.junit.jupiter.api.Test;

class NumberGuardTest {

	@Test
	void allowsTextWhoseNumbersAreAllInTheData() {
		assertThat(NumberGuard.allowed("Rohit has 45 off 30 balls", Set.of("45", "30", "7"))).isTrue();
		assertThat(NumberGuard.allowed("No numbers here", Set.of())).isTrue();
	}

	@Test
	void rejectsAnInventedNumber() {
		assertThat(NumberGuard.allowed("Rohit has 46 off 30 balls", Set.of("45", "30"))).isFalse();
		assertThat(NumberGuard.allowed("The score is 999", Set.of("99", "9"))).isFalse();
	}

	@Test
	void treatsDecimalsAndLeadingZerosAsTheSameNumber() {
		assertThat(NumberGuard.allowed("run rate 7.50", Set.of("7.5"))).isTrue();
		assertThat(NumberGuard.allowed("over 07", Set.of("7"))).isTrue();
		assertThat(NumberGuard.allowed("overs 3.4", Set.of("3", "4"))).isFalse();
	}

}
