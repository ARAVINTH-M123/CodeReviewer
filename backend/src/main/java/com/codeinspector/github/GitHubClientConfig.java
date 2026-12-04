package com.codeinspector.github;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

@Configuration
public class GitHubClientConfig {
	@Bean
	RestClient gitHubRestClient(GitHubClientProperties properties) {
		return RestClient.builder()
				.baseUrl(properties.baseUrl())
				.defaultHeader("Accept", "application/vnd.github+json")
				.defaultHeader("X-GitHub-Api-Version", "2022-11-28")
				.build();
	}
} 