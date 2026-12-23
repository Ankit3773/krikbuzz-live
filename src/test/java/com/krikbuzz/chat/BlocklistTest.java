package com.krikbuzz.chat;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class BlocklistTest {

	private final Blocklist blocklist;

	BlocklistTest() throws Exception {
		blocklist = new Blocklist();
	}

	@Test
	void catchesWordsAnyCaseAndCommonDodges() {
		assertThat(blocklist.matches("you are a CHUTIYA")).isTrue();
		assertThat(blocklist.matches("chut1ya bowler")).isTrue();
		assertThat(blocklist.matches("what the fuuuuck")).isTrue();
		assertThat(blocklist.matches("f*ck this umpire")).isTrue();
		assertThat(blocklist.matches("$hit shot")).isTrue();
		assertThat(blocklist.matches("teri maa ki")).isTrue();
	}

	@Test
	void allowsBanterAndWordsThatOnlyContainABlockedWord() {
		assertThat(blocklist.matches("What a shot! Kohli is on fire")).isFalse();
		assertThat(blocklist.matches("Let's assess the pitch")).isFalse();
		assertThat(blocklist.matches("Scunthorpe fans say hi")).isFalse();
		assertThat(blocklist.matches("bowling was rubbish today")).isFalse();
		assertThat(blocklist.matches("150/3 after 20")).isFalse();
	}

}
