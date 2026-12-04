package com.codeinspector.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.security")
public record SecurityProperties(
                String jwtSecret,
                Integer jwtExpiryHours,
                String seedAdminEmail,
                String seedAdminPassword
) {
        public SecurityProperties {
                jwtExpiryHours = jwtExpiryHours == null || jwtExpiryHours <= 0 ? 12 : jwtExpiryHours;
                seedAdminEmail = seedAdminEmail == null ? "" : seedAdminEmail.trim();
                seedAdminPassword = seedAdminPassword == null ? "" : seedAdminPassword;
        }
}
