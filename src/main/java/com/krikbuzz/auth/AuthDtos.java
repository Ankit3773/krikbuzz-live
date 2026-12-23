package com.krikbuzz.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Request and response bodies for /api/auth. Records, so entities never leave the service layer. */
public final class AuthDtos {

	private AuthDtos() {
	}

	public record SignupRequest(@NotBlank @Email @Size(max = 254) String email,
			@NotBlank @Size(min = 8, max = 100) String password, @NotBlank @Size(min = 1, max = 50) String name) {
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
