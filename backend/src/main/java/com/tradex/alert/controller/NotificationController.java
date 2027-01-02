package com.tradex.alert.controller;

import com.tradex.alert.entity.Notification;
import com.tradex.alert.repository.NotificationRepository;
import com.tradex.auth.security.SecurityUtils;
import com.tradex.common.exception.TradeXException;
import com.tradex.common.response.ApiResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/notifications")
public class NotificationController {

    private final NotificationRepository notificationRepository;

    public NotificationController(NotificationRepository notificationRepository) {
        this.notificationRepository = notificationRepository;
    }

    @GetMapping
    public ApiResponse<Page<Notification>> list(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        int safePage = Math.max(0, page);
        int safeSize = Math.max(1, Math.min(size, 100));
        return ApiResponse.ok(notificationRepository.findByUserIdOrderByCreatedAtDesc(
                SecurityUtils.currentUserId(), PageRequest.of(safePage, safeSize)));
    }

    @GetMapping("/unread-count")
    public ApiResponse<Map<String, Long>> unreadCount() {
        long count = notificationRepository.countByUserIdAndReadFalse(SecurityUtils.currentUserId());
        return ApiResponse.ok(Map.of("unreadCount", count));
    }

    @PatchMapping("/{id}/read")
    @Transactional
    public ApiResponse<Notification> markRead(@PathVariable UUID id) {
        Notification n = notificationRepository.findByIdAndUserId(id, SecurityUtils.currentUserId())
                .orElseThrow(() -> new TradeXException("Notification not found", HttpStatus.NOT_FOUND));
        if (!n.isRead()) {
            n.setRead(true);
            n.setReadAt(Instant.now());
            notificationRepository.save(n);
        }
        return ApiResponse.ok(n);
    }

    @PostMapping("/read-all")
    @Transactional
    public ApiResponse<Map<String, Integer>> markAllRead() {
        int updated = notificationRepository.markAllRead(SecurityUtils.currentUserId(), Instant.now());
        return ApiResponse.ok(Map.of("updated", updated));
    }

    @DeleteMapping("/{id}")
    @Transactional
    public ApiResponse<Void> delete(@PathVariable UUID id) {
        Notification n = notificationRepository.findByIdAndUserId(id, SecurityUtils.currentUserId())
                .orElseThrow(() -> new TradeXException("Notification not found", HttpStatus.NOT_FOUND));
        notificationRepository.delete(n);
        return ApiResponse.ok("Notification deleted", null);
    }
}
