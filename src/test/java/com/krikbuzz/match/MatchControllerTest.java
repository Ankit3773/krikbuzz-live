package com.krikbuzz.match;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.krikbuzz.support.LiveMatchTestBase;

import tools.jackson.core.type.TypeReference;

/** Read endpoints over real HTTP. */
class MatchControllerTest extends LiveMatchTestBase {

	private HttpResponse<String> get(String path) throws Exception {
		return HttpClient.newHttpClient()
			.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).GET().build(),
					HttpResponse.BodyHandlers.ofString());
	}

	@Test
	void matchesListsDemo() throws Exception {
		runner.bowlNow(3);
		HttpResponse<String> r = get("/api/matches");

		assertThat(r.statusCode()).isEqualTo(200);
		assertThat(r.body()).contains("\"id\":\"demo\"").contains("\"lastSeq\":3");
	}

	@Test
	void ballsSinceReturnsOnlyLaterBallsInOrder() throws Exception {
		runner.bowlNow(10);
		HttpResponse<String> r = get("/api/matches/demo/balls?since=4");

		assertThat(r.statusCode()).isEqualTo(200);
		Map<String, List<BallDto>> body = json.readValue(r.body(), new TypeReference<Map<String, List<BallDto>>>() {
		});
		assertThat(body.get("balls")).extracting(BallDto::seq).containsExactlyElementsOf(range(5, 10));
	}

	@Test
	void missingSinceMeansEverything() throws Exception {
		runner.bowlNow(4);
		Map<String, List<BallDto>> body = json.readValue(get("/api/matches/demo/balls").body(),
				new TypeReference<Map<String, List<BallDto>>>() {
				});
		assertThat(body.get("balls")).hasSize(4);
	}

	@Test
	void unknownMatchIs404ProblemDetail() throws Exception {
		HttpResponse<String> r = get("/api/matches/nope/balls?since=0");

		assertThat(r.statusCode()).isEqualTo(404);
		assertThat(r.headers().firstValue("Content-Type")).hasValueSatisfying((v) -> assertThat(v).contains("application/problem+json"));
	}

	@Test
	void badSinceIs400() throws Exception {
		assertThat(get("/api/matches/demo/balls?since=abc").statusCode()).isEqualTo(400);
		assertThat(get("/api/matches/demo/balls?since=-1").statusCode()).isEqualTo(400);
	}

}
