package com.codeinspector.exception;

public class WebhookSignatureException extends RuntimeException {

	public WebhookSignatureException(String message) {
		super(message);
	}
}