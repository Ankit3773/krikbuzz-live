package com.krikbuzz.common.error;

/** Maps to 400 ProblemDetail. */
public class BadRequestException extends RuntimeException {

	public BadRequestException(String message) {
		super(message);
	}

}
