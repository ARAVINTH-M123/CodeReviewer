package com.codeinspector.dto;

import java.time.Instant;

public record AuditLogDto(
		Long id,
		String actor,
		String action,
		String entityType,
		Long entityId,
		String details,
		Instant createdAt
) {
}
