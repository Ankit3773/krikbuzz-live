package com.krikbuzz.common.error;

/** Maps to 401 ProblemDetail (e.g. wrong login). */
public class UnauthorizedException extends RuntimeException {

	public UnauthorizedException(String message) {
		super(message);
	}

}
