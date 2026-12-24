package com.krikbuzz.auth;

import java.nio.charset.StandardCharsets;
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
import com.krikbuzz.chat.Blocklist;
import com.krikbuzz.common.error.BadRequestException;
import com.krikbuzz.common.error.ConflictException;
import com.krikbuzz.common.error.UnauthorizedException;

/** Signup (always a FAN) and login. Same message for unknown email and wrong password, so emails can't be probed. */
@Service
public class AuthService {

	private final UserRepository users;

	private final PasswordEncoder encoder;

	private final JwtService jwt;

	private final Clock clock;

	private final Blocklist blocklist;

	/** BCrypt only reads 72 bytes and Spring refuses more. Letters in Hindi and other scripts take 3 bytes each. */
	private static final int MAX_PASSWORD_BYTES = 72;

	/** A real BCrypt hash to check against when the email is unknown, so both failures take the same time. */
	private final String dummyHash;

	public AuthService(UserRepository users, PasswordEncoder encoder, JwtService jwt, Clock clock,
			Blocklist blocklist) {
		this.users = users;
		this.encoder = encoder;
		this.jwt = jwt;
		this.clock = clock;
		this.blocklist = blocklist;
		this.dummyHash = encoder.encode("not-a-real-password-just-for-timing");
	}

	@Transactional
	public AuthResponse signup(SignupRequest req) {
		if (req.password().getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES) {
			throw new BadRequestException("Password is too long. Use a shorter one.");
		}
		if (blocklist.matches(req.name())) { // names show on the public leaderboard and in chat
			throw new BadRequestException("Please choose a different name.");
		}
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
