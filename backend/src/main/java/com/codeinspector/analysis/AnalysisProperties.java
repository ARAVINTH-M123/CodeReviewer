package com.codeinspector.analysis;

import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration of the static analysis engine.
 */
@ConfigurationProperties(prefix = "app.analysis")
public record AnalysisProperties(
		Docker docker,
		List<String> enabledAnalyzers,
		Integer maxFiles,
		Long maxFileSizeBytes,
		Integer jobTimeoutMinutes,
		Integer maxAttempts
) {
	public AnalysisProperties {
		docker = docker == null ? new Docker(true, "codeinspector/analyzer-nodejs:latest",
				"codeinspector/osv-scanner:latest", "codeinspector/analyzer-jdk:latest",
				"1.0", "1g", 180, 120) : docker;
		enabledAnalyzers = enabledAnalyzers == null
				? List.of("pmd", "checkstyle", "eslint-tsc", "osv")
				: enabledAnalyzers;
		maxFiles = maxFiles == null || maxFiles <= 0 ? 200 : maxFiles;
		maxFileSizeBytes = maxFileSizeBytes == null || maxFileSizeBytes <= 0 ? 2_097_152L : maxFileSizeBytes;
		jobTimeoutMinutes = jobTimeoutMinutes == null || jobTimeoutMinutes <= 0 ? 30 : jobTimeoutMinutes;
		maxAttempts = maxAttempts == null || maxAttempts <= 0 ? 3 : maxAttempts;
	}

	public record Docker(
			boolean enabled,
			String nodeImage,
			String osvImage,
			String jdkImage,
			String cpuLimit,
			String memoryLimit,
			Integer timeoutSeconds,
			Integer osvTimeoutSeconds
	) {
	}

	public boolean analyzerEnabled(String analyzer) {
		return enabledAnalyzers.stream().map(String::trim).anyMatch(a -> a.equalsIgnoreCase(analyzer));
	}
}
