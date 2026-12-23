package com.krikbuzz.common.security;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

import jakarta.servlet.http.HttpServletResponse;

import org.springframework.http.HttpStatus;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;

import tools.jackson.databind.json.JsonMapper;

/** 401 and 403 from the security chain, in the same application/problem+json shape as every other error. */
public class ProblemJsonWriter {

	private final JsonMapper json;

	public ProblemJsonWriter(JsonMapper json) {
		this.json = json;
	}

	public AuthenticationEntryPoint unauthorized() {
		return (request, response, e) -> write(response, HttpStatus.UNAUTHORIZED, "Log in to do this");
	}

	public AccessDeniedHandler forbidden() {
		return (request, response, e) -> write(response, HttpStatus.FORBIDDEN, "You don't have permission to do this");
	}

	private void write(HttpServletResponse response, HttpStatus status, String detail) throws IOException {
		Map<String, Object> body = new LinkedHashMap<>();
		body.put("type", "about:blank");
		body.put("title", status.getReasonPhrase());
		body.put("status", status.value());
		body.put("detail", detail);
		response.setStatus(status.value());
		response.setContentType("application/problem+json");
		response.getWriter().write(json.writeValueAsString(body));
	}

}
