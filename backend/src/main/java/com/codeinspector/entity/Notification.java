package com.codeinspector.entity;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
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
		name = "notifications",
		indexes = {
			@Index(name = "idx_notifications_user_read", columnList = "user_id, read_at"),
			@Index(name = "idx_notifications_created_at", columnList = "created_at")
		}
)
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Notification {

	public static Notification create(AppUser user, NotificationType type, String title, String body, String link) {
		Notification notification = new Notification();
		notification.user = user;
		notification.type = type;
		notification.title = title;
		notification.body = body;
		notification.link = link;
		notification.createdAt = Instant.now();
		return notification;
	}

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "user_id", nullable = false, foreignKey = @ForeignKey(name = "fk_notifications_user"))
	private AppUser user;

	@Enumerated(EnumType.STRING)
	@Column(name = "type", nullable = false, length = 64)
	private NotificationType type;

	@Column(name = "title", nullable = false, length = 255)
	private String title;

	@Column(name = "body", columnDefinition = "text")
	private String body;

	@Column(name = "link", length = 1024)
	private String link;

	@Column(name = "read_at")
	private Instant readAt;

	@Column(name = "created_at", nullable = false)
	private Instant createdAt;
}
