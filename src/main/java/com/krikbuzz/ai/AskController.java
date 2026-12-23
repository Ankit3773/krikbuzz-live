package com.krikbuzz.ai;

import java.util.Map;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.krikbuzz.auth.AuthUser;

/** Public: anyone can ask. Logged-in fans are rate-limited by account, others by IP (Nginx sets X-Real-IP). */
@RestController
public class AskController {

	public record AskRequest(String question) {
	}

	private final AskService ask;

	public AskController(AskService ask) {
		this.ask = ask;
	}

	@PostMapping("/api/matches/{id}/ask")
	public Map<String, String> ask(@PathVariable String id, @RequestBody AskRequest req,
			@AuthenticationPrincipal AuthUser user, HttpServletRequest http) {
		String ip = http.getHeader("X-Real-IP");
		if (ip == null || ip.isBlank()) {
			ip = http.getRemoteAddr();
		}
		return Map.of("answer", ask.answer(id, req.question(), user == null ? null : user.id(), ip));
	}

}
