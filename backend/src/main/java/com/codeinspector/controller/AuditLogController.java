package com.codeinspector.controller;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.codeinspector.dto.AuditLogDto;
import com.codeinspector.dto.PagedResponse;
import com.codeinspector.repository.AuditLogRepository;

@RestController
@RequestMapping("/api/audit-logs")
@PreAuthorize("hasRole('MANAGER')")
public class AuditLogController {

	private final AuditLogRepository auditLogRepository;

	public AuditLogController(AuditLogRepository auditLogRepository) {
		this.auditLogRepository = auditLogRepository;
	}

	@GetMapping
	public ResponseEntity<PagedResponse<AuditLogDto>> listAuditLogs(
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "20") int size) {

		Pageable pageable = PageRequest.of(page, Math.min(size, 100), Sort.by(Sort.Direction.DESC, "createdAt"));
		return ResponseEntity.ok(PagedResponse.from(
				auditLogRepository.findAllByOrderByCreatedAtDesc(pageable).map(log -> new AuditLogDto(
						log.getId(),
						log.getActor() == null ? null : log.getActor().getFullName(),
						log.getAction(),
						log.getEntityType(),
						log.getEntityId(),
						log.getDetails(),
						log.getCreatedAt()))));
	}
}
