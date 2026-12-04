package com.codeinspector.controller;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.codeinspector.dto.NotificationDto;
import com.codeinspector.dto.PagedResponse;
import com.codeinspector.entity.Notification;
import com.codeinspector.notification.NotificationService;
import com.codeinspector.security.AppUserPrincipal;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

	private final NotificationService notificationService;

	public NotificationController(NotificationService notificationService) {
		this.notificationService = notificationService;
	}

	@GetMapping
	public ResponseEntity<PagedResponse<NotificationDto>> listNotifications(
			@AuthenticationPrincipal AppUserPrincipal principal,
			@RequestParam(defaultValue = "false") boolean unreadOnly,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "20") int size) {

		Pageable pageable = PageRequest.of(page, Math.min(size, 100), Sort.by(Sort.Direction.DESC, "createdAt"));
		return ResponseEntity.ok(PagedResponse.from(
				notificationService.listForUser(principal.getId(), unreadOnly, pageable)
						.map(this::toDto)));
	}

	@GetMapping("/unread-count")
	public ResponseEntity<UnreadCountDto> unreadCount(@AuthenticationPrincipal AppUserPrincipal principal) {
		return ResponseEntity.ok(new UnreadCountDto(
				notificationService.unreadCount(principal.getId())));
	}

	@PostMapping("/{id}/read")
	public ResponseEntity<Void> markRead(
			@AuthenticationPrincipal AppUserPrincipal principal,
			@PathVariable Long id) {
		notificationService.markRead(principal.getId(), id);
		return ResponseEntity.noContent().build();
	}

	@PostMapping("/read-all")
	public ResponseEntity<Void> markAllRead(@AuthenticationPrincipal AppUserPrincipal principal) {
		notificationService.markAllRead(principal.getId());
		return ResponseEntity.noContent().build();
	}

	private NotificationDto toDto(Notification notification) {
		return new NotificationDto(
				notification.getId(),
				notification.getType().name(),
				notification.getTitle(),
				notification.getBody(),
				notification.getLink(),
				notification.getReadAt(),
				notification.getCreatedAt());
	}

	public record UnreadCountDto(long unreadCount) {
	}
}
