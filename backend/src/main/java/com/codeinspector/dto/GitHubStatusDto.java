package com.codeinspector.dto;

import java.time.Instant;
import java.util.List;

public record GitHubStatusDto(
                String mode,
                boolean appConfigured,
                boolean installationConfigured,
                long installationCount,
                long repositoryCount,
                String appConfigurationUrl,
                List<InstallationDto> installations
) {
}
