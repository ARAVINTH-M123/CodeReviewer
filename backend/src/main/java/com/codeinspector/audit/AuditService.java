package com.codeinspector.audit;

import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.codeinspector.entity.AppUser;
import com.codeinspector.entity.AuditLog;
import com.codeinspector.repository.AuditLogRepository;
import com.codeinspector.security.AppUserPrincipal;

/**
 * Central audit trail. Audit records are persisted in a separate transaction
 * so that they survive business-transaction failures.
 */
@Service
public class AuditService {

	private static final Logger logger = LoggerFactory.getLogger(AuditService.class);

	private final AuditLogRepository auditLogRepository;

	public AuditService(AuditLogRepository auditLogRepository) {
		this.auditLogRepository = auditLogRepository;
	}

	@Transactional(propagation = Propagation.REQUIRES_NEW)
	public void record(AppUser actor, String action, String entityType, Long entityId, String details) {
		try {
			auditLogRepository.save(AuditLog.create(actor, action, entityType, entityId, details));
		} catch (RuntimeException exception) {
			logger.warn("Failed to persist audit log for action {}", action, exception);
		}
	}

	public void record(AppUserPrincipal principal, String action, String entityType, Long entityId, String details) {
		record(principal == null ? null : principal.user(), action, entityType, entityId, details);
	}

	public void record(Optional<AppUserPrincipal> principal, String action, String entityType, Long entityId, String details) {
		record(principal.orElse(null), action, entityType, entityId, details);
	}
}
