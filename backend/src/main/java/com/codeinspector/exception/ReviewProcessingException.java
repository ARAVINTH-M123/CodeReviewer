package com.codeinspector.exception;

public class ReviewProcessingException extends RuntimeException {

	public ReviewProcessingException(String message) {
		super(message);
	}

	public ReviewProcessingException(String message, Throwable cause) {
		super(message, cause);
	}
}