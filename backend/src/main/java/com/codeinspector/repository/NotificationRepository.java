package com.codeinspector.repository;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import com.codeinspector.entity.Notification;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

	Page<Notification> findByUserIdOrderByCreatedAtDesc(Long userId, Pageable pageable);

	Page<Notification> findByUserIdAndReadAtIsNullOrderByCreatedAtDesc(Long userId, Pageable pageable);

	long countByUserIdAndReadAtIsNull(Long userId);

	List<Notification> findTop5ByUserIdOrderByCreatedAtDesc(Long userId);

	long deleteByUserId(Long userId);
}
