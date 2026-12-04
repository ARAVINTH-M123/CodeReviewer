package com.codeinspector.entity;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(
		name = "audit_logs",
		indexes = {
			@Index(name = "idx_audit_logs_actor", columnList = "actor_id"),
			@Index(name = "idx_audit_logs_created_at", columnList = "created_at")
		}
)
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AuditLog {

	public static AuditLog create(AppUser actor, String action, String entityType, Long entityId, String details) {
		AuditLog auditLog = new AuditLog();
		auditLog.actor = actor;
		auditLog.action = action;
		auditLog.entityType = entityType;
		auditLog.entityId = entityId;
		auditLog.details = details;
		auditLog.createdAt = Instant.now();
		return auditLog;
	}

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "actor_id", foreignKey = @ForeignKey(name = "fk_audit_logs_actor"))
	private AppUser actor;

	@Column(name = "action", nullable = false, length = 64)
	private String action;

	@Column(name = "entity_type", length = 64)
	private String entityType;

	@Column(name = "entity_id")
	private Long entityId;

	@Column(name = "details", columnDefinition = "text")
	private String details;

	@Column(name = "created_at", nullable = false)
	private Instant createdAt;
}
