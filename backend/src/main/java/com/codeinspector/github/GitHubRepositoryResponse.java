package com.codeinspector.github;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonIgnoreProperties(ignoreUnknown = true)
public record GitHubRepositoryResponse(
		Long id,
		String name,
		String full_name,
		GitHubRepositoryOwnerResponse owner,
		@JsonProperty("private") Boolean privateRepository,
		String html_url,
		String clone_url,
		String default_branch,
		String description,
		String language,
		String created_at,
		String updated_at,
		String pushed_at
) {
	public boolean isPrivateRepository() {
		return Boolean.TRUE.equals(privateRepository);
	}
}