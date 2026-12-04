package com.codeinspector.github;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record GitHubAppInstallationResponse(
		Long id,
		GitHubAccountResponse account,
		Long app_id,
		String html_url,
		String app_slug,
		String created_at,
		String updated_at,
		String suspended_at
) {
	public String account_login() {
		return account == null ? null : account.login();
	}

	public String account_type() {
		return account == null ? null : account.type();
	}
}
