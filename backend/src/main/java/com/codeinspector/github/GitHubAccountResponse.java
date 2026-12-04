package com.codeinspector.github;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record GitHubAccountResponse(Long id, String login, String type, String name) {
}
