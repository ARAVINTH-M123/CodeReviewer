package com.codeinspector.exception;

public class WebhookPayloadException extends RuntimeException {

	public WebhookPayloadException(String message) {
		super(message);
	}
}