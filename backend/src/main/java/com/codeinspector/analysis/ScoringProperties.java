package com.codeinspector.analysis;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Deterministic, documented quality-score and technical-debt configuration.
 *
 * Quality score = max(0, 100 - (wCritical*C + wHigh*H + wMedium*M + wLow*L))
 *
 * Technical debt = sum of remediation effort estimates (minutes) of the
 * findings of a run. Both weight sets are configurable; the defaults preserve
 * the formula used by the original implementation.
 */
@ConfigurationProperties(prefix = "app.scoring")
public record ScoringProperties(
		Weights weights,
		Remediation remediation
) {
	public ScoringProperties {
		weights = weights == null ? new Weights(25.0, 12.5, 6.0, 2.0) : weights;
		remediation = remediation == null ? new Remediation(240, 120, 30, 10) : remediation;
	}

	public record Weights(double critical, double high, double medium, double low) {
	}

	public record Remediation(int critical, int high, int medium, int low) {
	}

	public int defaultRemediationMinutes(com.codeinspector.entity.IssueSeverity severity) {
		return switch (severity) {
			case CRITICAL -> remediation.critical();
			case HIGH -> remediation.high();
			case MEDIUM -> remediation.medium();
			case LOW -> remediation.low();
		};
	}
}
