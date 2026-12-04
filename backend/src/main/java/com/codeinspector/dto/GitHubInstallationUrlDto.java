package com.codeinspector.dto;

import java.time.Instant;

public record GitHubInstallationUrlDto(String url, Instant expiresAt) {
}
