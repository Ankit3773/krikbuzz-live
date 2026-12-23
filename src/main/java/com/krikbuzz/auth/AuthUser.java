package com.krikbuzz.auth;

/** Who is calling, taken from a valid JWT: user id and role (FAN or ADMIN). */
public record AuthUser(long id, String role) {
}
