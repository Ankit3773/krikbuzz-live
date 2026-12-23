package com.krikbuzz.auth;

import java.time.Clock;
import java.time.Duration;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.krikbuzz.auth.AuthDtos.AuthResponse;
import com.krikbuzz.auth.AuthDtos.LoginRequest;
import com.krikbuzz.auth.AuthDtos.SignupRequest;
import com.krikbuzz.common.SlidingWindowRateLimiter;
import com.krikbuzz.common.error.TooManyRequestsException;

/**
 * Signup and login, limited per client IP (Nginx sets X-Real-IP) so passwords can't be guessed at speed and
 * accounts can't be mass-created. The limit is shared by both endpoints.
 */
@RestController
public class AuthController {

	private final AuthService auth;

	private final SlidingWindowRateLimiter limiter;

	public AuthController(AuthService auth, Clock clock,
			@Value("${krikbuzz.auth.attempts-per-minute:20}") int attemptsPerMinute) {
		this.auth = auth;
		this.limiter = new SlidingWindowRateLimiter(clock, attemptsPerMinute, Duration.ofMinutes(1));
	}

	@PostMapping("/api/auth/signup")
	@ResponseStatus(HttpStatus.CREATED)
	public AuthResponse signup(@Valid @RequestBody SignupRequest req, HttpServletRequest http) {
		checkLimit(http);
		return auth.signup(req);
	}

	@PostMapping("/api/auth/login")
	public AuthResponse login(@Valid @RequestBody LoginRequest req, HttpServletRequest http) {
		checkLimit(http);
		return auth.login(req);
	}

	private void checkLimit(HttpServletRequest http) {
		String ip = http.getHeader("X-Real-IP");
		if (ip == null || ip.isBlank()) {
			ip = http.getRemoteAddr();
		}
		SlidingWindowRateLimiter.Decision d = limiter.tryAcquire("auth:" + ip);
		if (!d.allowed()) {
			throw new TooManyRequestsException("Too many login or signup attempts. Try again shortly.", d.retryAfterSeconds());
		}
	}

}
