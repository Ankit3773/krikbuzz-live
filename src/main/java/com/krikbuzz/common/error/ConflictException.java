package com.krikbuzz.common.error;

/** Maps to 409 ProblemDetail. */
public class ConflictException extends RuntimeException {

	public ConflictException(String message) {
		super(message);
	}

}
