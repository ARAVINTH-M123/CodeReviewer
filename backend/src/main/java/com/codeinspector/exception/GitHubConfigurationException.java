package com.codeinspector.exception;

/**
 * Raised when the GitHub App integration has not been configured correctly.
 */
public class GitHubConfigurationException extends RuntimeException {

	public GitHubConfigurationException(String message) {
		super(message);
	}

	public GitHubConfigurationException(String message, Throwable cause) {
		super(message, cause);
	}
}
