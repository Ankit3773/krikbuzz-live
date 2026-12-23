package com.krikbuzz.ai;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import com.krikbuzz.match.score.Delivery;
import com.krikbuzz.match.score.ExtraType;
import com.krikbuzz.match.score.InningsState;
import com.krikbuzz.match.score.ScoreCalculator;
import com.krikbuzz.sim.PlannedDelivery;

import tools.jackson.databind.json.JsonMapper;

/** The guard on each AI line, and parsing the LLM's reply. No Spring, no LLM. */
class CommentaryRulesTest {

	/** First ball of the innings, hit for four: score after 4/0, overs 0.1. */
	private final PlannedDelivery four = delivery(new Delivery(4, ExtraType.NONE, false, null));

	@Test
	void lineUsingOnlyThisBallsNumbersIsAccepted() {
		assertThat(CommentaryService.acceptable("Rohit drives it for 4, and the score moves to 4/0.", four)).isTrue();
		assertThat(CommentaryService.acceptable("Glorious cover drive to the fence!", four)).isTrue();
	}

	@Test
	void inventedNumberOrOverlongLineIsRejected() {
		assertThat(CommentaryService.acceptable("Rohit smashes it for 6!", four)).isFalse();
		assertThat(CommentaryService.acceptable("That takes him to 50.", four)).isFalse();
		assertThat(CommentaryService.acceptable("", four)).isFalse();
		assertThat(CommentaryService.acceptable("word ".repeat(26), four)).isFalse();
	}

	@Test
	void parsesPlainOrFencedJsonAndRejectsAnythingElse() {
		CommentaryService service = new CommentaryService(null, null, null, null, JsonMapper.builder().build());

		assertThat(service.parse("{\"lines\":[\"a\",\"b\"]}")).containsExactly("a", "b");
		assertThat(service.parse("```json\n{\"lines\": [\"a\"]}\n```")).containsExactly("a");
		assertThat(service.parse("Sorry, I can't do that.")).isNull();
		assertThat(service.parse("{\"lines\": not json}")).isNull();
	}

	private static PlannedDelivery delivery(Delivery d) {
		return new PlannedDelivery(1, 1, 0, d, "Rohit", "Starc", ScoreCalculator.apply(InningsState.start(1, null), d));
	}

}
