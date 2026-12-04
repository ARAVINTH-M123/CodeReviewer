package com.codeinspector.ai;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Properties of the (disconnected) AI module. The module is kept in the
 * source tree for academic reference but is not part of the analysis
 * workflow. No configuration is required: when nothing is set, the module
 * stays dormant and no external service is ever contacted.
 */
@ConfigurationProperties(prefix = "app.ai")
public record AIServiceProperties(
		AIProvider provider,
		ProviderSettings ollama,
		ProviderSettings gemini,
		ProviderSettings openai,
		ProviderSettings claude
) {
	public AIServiceProperties {
		provider = provider == null ? AIProvider.DUMMY : provider;
		ollama = ollama == null ? new ProviderSettings(null, null, null) : ollama;
		gemini = gemini == null ? new ProviderSettings(null, null, null) : gemini;
		openai = openai == null ? new ProviderSettings(null, null, null) : openai;
		claude = claude == null ? new ProviderSettings(null, null, null) : claude;
	}

	public record ProviderSettings(
			String baseUrl,
			String apiKey,
			String model
	) {
	}
}
