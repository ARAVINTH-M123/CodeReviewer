package com.codeinspector.analysis;

/**
 * Thrown when a container-based analyzer cannot run because the required
 * infrastructure (Docker) is unavailable. The analysis run continues with the
 * remaining analyzers and the analyzer is reported as skipped.
 */
public class AnalyzerUnavailableException extends RuntimeException {

	public AnalyzerUnavailableException(String message) {
		super(message);
	}
}
