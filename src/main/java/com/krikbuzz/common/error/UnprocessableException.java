package com.krikbuzz.common.error;

/** 422: the request was valid but we won't accept its content (e.g. a chat message blocked by moderation). */
public class UnprocessableException extends RuntimeException {

	public UnprocessableException(String message) {
		super(message);
	}

}
