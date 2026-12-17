
package com.nettguru.springapp.notifications.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.nettguru.springapp.notifications.dto.ClientNotificationResponse;
import com.nettguru.springapp.notifications.service.ClientNotificationService;

@RestController
@RequestMapping("/api/client/notifications")
public class ClientNotificationController {

    private final ClientNotificationService notificationService;

    public ClientNotificationController(
            ClientNotificationService notificationService) {
        this.notificationService = notificationService;
    }

    // GET ALL CLIENT NOTIFICATIONS
    @GetMapping
    public ResponseEntity<List<ClientNotificationResponse>> getMyNotifications(
            Authentication authentication) {

        return ResponseEntity.ok(
                notificationService.getMyNotifications(authentication));
    }

    // GET UNREAD NOTIFICATION COUNT
    @GetMapping("/unread-count")
    public ResponseEntity<Long> getUnreadCount(
            Authentication authentication) {

        return ResponseEntity.ok(
                notificationService.getUnreadCount(authentication));
    }

    // MARK NOTIFICATION AS READ
    @PatchMapping("/{notificationId}/read")
    public ResponseEntity<ClientNotificationResponse> markAsRead(
            @PathVariable Long notificationId,
            Authentication authentication) {

        return ResponseEntity.ok(
                notificationService.markAsRead(
                        notificationId, authentication));
    }
}
