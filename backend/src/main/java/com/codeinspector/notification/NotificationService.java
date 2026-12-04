package com.codeinspector.notification;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.codeinspector.entity.AppUser;
import com.codeinspector.entity.Notification;
import com.codeinspector.entity.NotificationType;
import com.codeinspector.repository.AppUserRepository;
import com.codeinspector.repository.NotificationRepository;

@Service
public class NotificationService {

	private final NotificationRepository notificationRepository;
	private final AppUserRepository appUserRepository;

	public NotificationService(NotificationRepository notificationRepository, AppUserRepository appUserRepository) {
		this.notificationRepository = notificationRepository;
		this.appUserRepository = appUserRepository;
	}

	@Transactional
	public void notifyUser(AppUser user, NotificationType type, String title, String body, String link) {
		if (user == null || !user.isEnabled()) {
			return;
		}
		notificationRepository.save(Notification.create(user, type, title, body, link));
	}

	@Transactional
	public void notifyManagers(NotificationType type, String title, String body, String link) {
		List<AppUser> managers = appUserRepository.findAll().stream()
				.filter(user -> user.isManager() && user.isEnabled())
				.toList();
		managers.forEach(manager -> notifyUser(manager, type, title, body, link));
	}

	@Transactional(readOnly = true)
	public Page<Notification> listForUser(Long userId, boolean unreadOnly, Pageable pageable) {
		return unreadOnly
				? notificationRepository.findByUserIdAndReadAtIsNullOrderByCreatedAtDesc(userId, pageable)
				: notificationRepository.findByUserIdOrderByCreatedAtDesc(userId, pageable);
	}

	@Transactional(readOnly = true)
	public long unreadCount(Long userId) {
		return notificationRepository.countByUserIdAndReadAtIsNull(userId);
	}

	@Transactional
	public void markRead(Long userId, Long notificationId) {
		notificationRepository.findById(notificationId)
				.filter(notification -> notification.getUser().getId().equals(userId))
				.ifPresent(notification -> {
					if (notification.getReadAt() == null) {
						notification.setReadAt(java.time.Instant.now());
						notificationRepository.save(notification);
					}
				});
	}

	@Transactional
	public void markAllRead(Long userId) {
		notificationRepository.findByUserIdAndReadAtIsNullOrderByCreatedAtDesc(userId, Pageable.unpaged())
				.forEach(notification -> {
					notification.setReadAt(java.time.Instant.now());
					notificationRepository.save(notification);
				});
	}
}
