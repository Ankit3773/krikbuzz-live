package com.krikbuzz.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Request and response bodies for /api/auth. Records, so entities never leave the service layer. */
public final class AuthDtos {

	private AuthDtos() {
	}

	/** @Email alone accepts "asdf@asdf"; the pattern also needs a dot and an ending of 2+ characters. Format only: we send no mail. */
	static final String EMAIL_WITH_DOMAIN = "^[^@\\s]+@[^@\\s]+\\.[^@\\s.]{2,}$";

	public record SignupRequest(
			@NotBlank @Email(regexp = EMAIL_WITH_DOMAIN, message = "enter a full address, like name@example.com") @Size(max = 254) String email,
			@NotBlank @Size(min = 8, max = 72) String password,
			@NotBlank @Size(min = 1, max = 50) @Pattern(regexp = "\\P{Cntrl}*", message = "must not contain control characters") String name) {
	}

	public record LoginRequest(@NotBlank @Email String email, @NotBlank String password) {
	}

	public record UserDto(long id, String email, String name, String role) {

		static UserDto from(User u) {
			return new UserDto(u.getId(), u.getEmail(), u.getName(), u.getRole());
		}

	}

	public record AuthResponse(String token, UserDto user) {
	}

}
