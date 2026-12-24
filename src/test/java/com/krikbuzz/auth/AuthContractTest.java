package com.krikbuzz.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.krikbuzz.support.LiveMatchTestBase;

import tools.jackson.core.type.TypeReference;

/** M1 over real HTTP: signup, login, roles, and every error as problem+json. */
class AuthContractTest extends LiveMatchTestBase {

	static final String ADMIN_EMAIL = "admin@krikbuzz.test";
	static final String ADMIN_PASSWORD = "KbAdmin#2026live";
	static final String FAN_EMAIL = "fan@krikbuzz.test";
	static final String FAN_PASSWORD = "KbFan#2026live";

	private Map<String, Object> body(HttpResponse<String> r) {
		return json.readValue(r.body(), new TypeReference<Map<String, Object>>() {
		});
	}

	@SuppressWarnings("unchecked")
	private String tokenFor(String email, String password) throws Exception {
		HttpResponse<String> r = post("/api/auth/login", "{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}", null);
		assertThat(r.statusCode()).isEqualTo(200);
		return (String) body(r).get("token");
	}

	private static String randomEmail() {
		return "fan-" + UUID.randomUUID() + "@example.com";
	}

	@Test
	@SuppressWarnings("unchecked")
	void signupReturns201WithTokenAndAlwaysCreatesAFan() throws Exception {
		String email = randomEmail();
		HttpResponse<String> r = post("/api/auth/signup",
				"{\"email\":\"" + email + "\",\"password\":\"password123\",\"name\":\"Ravi\",\"role\":\"ADMIN\"}", null);

		assertThat(r.statusCode()).isEqualTo(201);
		Map<String, Object> b = body(r);
		assertThat((String) b.get("token")).isNotBlank();
		Map<String, Object> user = (Map<String, Object>) b.get("user");
		assertThat(user).containsEntry("email", email).containsEntry("name", "Ravi").containsEntry("role", "FAN");
		assertThat(user.get("id")).isNotNull();
	}

	@Test
	void duplicateEmailInAnotherCaseIs409() throws Exception {
		String email = randomEmail();
		assertThat(post("/api/auth/signup", "{\"email\":\"" + email + "\",\"password\":\"password123\",\"name\":\"A\"}", null)
			.statusCode()).isEqualTo(201);

		HttpResponse<String> again = post("/api/auth/signup",
				"{\"email\":\"" + email.toUpperCase() + "\",\"password\":\"password123\",\"name\":\"B\"}", null);
		assertThat(again.statusCode()).isEqualTo(409);
		assertThat(again.headers().firstValue("Content-Type").orElse("")).contains("application/problem+json");
	}

	@Test
	void loginWorksAndWrongPasswordOrUnknownEmailIs401() throws Exception {
		assertThat(tokenFor(FAN_EMAIL, FAN_PASSWORD)).isNotBlank();
		assertThat(post("/api/auth/login", "{\"email\":\"" + FAN_EMAIL + "\",\"password\":\"wrong-password\"}", null).statusCode())
			.isEqualTo(401);
		assertThat(post("/api/auth/login", "{\"email\":\"nobody@example.com\",\"password\":\"whatever1\"}", null).statusCode())
			.isEqualTo(401);
	}

	@Test
	void passwordTooLongForBcryptIs400Not500() throws Exception {
		String hindi24Letters = "\u0915".repeat(24); // 72 bytes: the most BCrypt takes
		assertThat(signup(hindi24Letters, "A").statusCode()).isEqualTo(201);
		assertThat(signup(hindi24Letters + "\u0915", "A").statusCode()).isEqualTo(400);
		assertThat(signup("p".repeat(73), "A").statusCode()).isEqualTo(400);
	}

	@Test
	void abusiveOrUnprintableNameIs400() throws Exception {
		assertThat(signup("password123", "Chut1ya").statusCode()).isEqualTo(400);
		assertThat(signup("password123", "a\\u0000b").statusCode()).isEqualTo(400);
		assertThat(signup("password123", "\u0905\u0902\u0915\u093f\u0924").statusCode()).isEqualTo(201); // a Hindi name is fine
	}

	private HttpResponse<String> signup(String password, String name) throws Exception {
		return post("/api/auth/signup",
				"{\"email\":\"" + randomEmail() + "\",\"password\":\"" + password + "\",\"name\":\"" + name + "\"}", null);
	}

	@Test
	void emailWithoutARealLookingDomainIs400() throws Exception {
		for (String email : new String[] { "asdf@asdf", "a@b.c", "a@b.", "@example.com", "two@@example.com" }) {
			HttpResponse<String> r = post("/api/auth/signup",
					"{\"email\":\"" + email + "\",\"password\":\"password123\",\"name\":\"A\"}", null);
			assertThat(r.statusCode()).as(email).isEqualTo(400);
			assertThat(r.body()).as(email).contains("\"email\"");
		}
	}

	@Test
	void badEmailOrShortPasswordOrMissingNameIs400ProblemJson() throws Exception {
		HttpResponse<String> badEmail = post("/api/auth/signup", "{\"email\":\"not-an-email\",\"password\":\"password123\",\"name\":\"A\"}", null);
		HttpResponse<String> shortPw = post("/api/auth/signup", "{\"email\":\"" + randomEmail() + "\",\"password\":\"short\",\"name\":\"A\"}", null);
		HttpResponse<String> noName = post("/api/auth/signup", "{\"email\":\"" + randomEmail() + "\",\"password\":\"password123\"}", null);

		for (HttpResponse<String> r : new HttpResponse[] { badEmail, shortPw, noName }) {
			assertThat(r.statusCode()).isEqualTo(400);
			assertThat(r.headers().firstValue("Content-Type").orElse("")).contains("application/problem+json");
		}
		assertThat(body(shortPw)).containsKey("errors");
	}

	@Test
	void simulateIs401WithoutToken403ForFanAnd200ForAdmin() throws Exception {
		assertThat(post("/api/matches/demo/simulate", "{\"balls\":2}", null).statusCode()).isEqualTo(401);
		assertThat(post("/api/matches/demo/simulate", "{\"balls\":2}", tokenFor(FAN_EMAIL, FAN_PASSWORD)).statusCode()).isEqualTo(403);

		HttpResponse<String> ok = post("/api/matches/demo/simulate", "{\"balls\":2}", tokenFor(ADMIN_EMAIL, ADMIN_PASSWORD));
		assertThat(ok.statusCode()).isEqualTo(200);
		assertThat(body(ok)).containsEntry("bowled", 2).containsEntry("lastSeq", 2);
	}

	@Test
	void simulateRejectsOutOfRangeAndUnknownMatch() throws Exception {
		String admin = tokenFor(ADMIN_EMAIL, ADMIN_PASSWORD);
		assertThat(post("/api/matches/demo/simulate", "{\"balls\":31}", admin).statusCode()).isEqualTo(400);
		assertThat(post("/api/matches/nope/simulate", "{\"balls\":1}", admin).statusCode()).isEqualTo(404);
	}

	@Test
	void garbageTokenIs401() throws Exception {
		assertThat(post("/api/matches/demo/simulate", "{}", "not.a.jwt").statusCode()).isEqualTo(401);
	}

	@Test
	void malformedJsonIs400NotA500() throws Exception {
		HttpResponse<String> r = post("/api/auth/signup", "{\"email\": ", null);
		assertThat(r.statusCode()).isEqualTo(400);
	}

	@Test
	void healthAndMatchesStayPublic() throws Exception {
		HttpResponse<String> health = http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/health")).build(),
				HttpResponse.BodyHandlers.ofString());
		HttpResponse<String> matches = http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/matches")).build(),
				HttpResponse.BodyHandlers.ofString());
		assertThat(health.statusCode()).isEqualTo(200);
		assertThat(matches.statusCode()).isEqualTo(200);
	}

}
