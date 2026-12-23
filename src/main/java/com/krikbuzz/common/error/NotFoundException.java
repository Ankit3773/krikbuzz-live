package com.krikbuzz.common.error;

/** Maps to 404 ProblemDetail. */
public class NotFoundException extends RuntimeException {

	public NotFoundException(String message) {
		super(message);
	}

}
