package com.krikbuzz.auth;

import java.time.Clock;
import java.util.Locale;
import java.util.Optional;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.krikbuzz.auth.AuthDtos.AuthResponse;
import com.krikbuzz.auth.AuthDtos.LoginRequest;
import com.krikbuzz.auth.AuthDtos.SignupRequest;
import com.krikbuzz.auth.AuthDtos.UserDto;
import com.krikbuzz.common.error.ConflictException;
import com.krikbuzz.common.error.UnauthorizedException;

/** Signup (always a FAN) and login. Same message for unknown email and wrong password, so emails can't be probed. */
@Service
public class AuthService {

	private final UserRepository users;

	private final PasswordEncoder encoder;

	private final JwtService jwt;

	private final Clock clock;

	/** A real BCrypt hash to check against when the email is unknown, so both failures take the same time. */
	private final String dummyHash;

	public AuthService(UserRepository users, PasswordEncoder encoder, JwtService jwt, Clock clock) {
		this.users = users;
		this.encoder = encoder;
		this.jwt = jwt;
		this.clock = clock;
		this.dummyHash = encoder.encode("not-a-real-password-just-for-timing");
	}

	@Transactional
	public AuthResponse signup(SignupRequest req) {
		String email = req.email().trim().toLowerCase(Locale.ROOT);
		if (users.existsByEmailIgnoreCase(email)) {
			throw new ConflictException("An account with this email already exists");
		}
		User user;
		try {
			user = users.saveAndFlush(new User(email, encoder.encode(req.password()), req.name().trim(), "FAN", clock.instant()));
		}
		catch (DataIntegrityViolationException e) {
			// Two signups with the same email at the same moment: the unique index decides.
			throw new ConflictException("An account with this email already exists");
		}
		return new AuthResponse(jwt.issue(user), UserDto.from(user));
	}

	@Transactional(readOnly = true)
	public AuthResponse login(LoginRequest req) {
		Optional<User> found = users.findByEmailIgnoreCase(req.email().trim());
		// Always run one BCrypt check: an unknown email must not answer faster than a wrong password.
		boolean ok = encoder.matches(req.password(), found.map(User::getPasswordHash).orElse(dummyHash));
		if (found.isEmpty() || !ok) {
			throw new UnauthorizedException("Wrong email or password");
		}
		User user = found.get();
		return new AuthResponse(jwt.issue(user), UserDto.from(user));
	}

}
