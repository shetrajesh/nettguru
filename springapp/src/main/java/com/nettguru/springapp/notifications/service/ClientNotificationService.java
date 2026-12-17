
package com.nettguru.springapp.notifications.service;

import java.time.Instant;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.nettguru.springapp.entity.AdminUser;
import com.nettguru.springapp.entity.Client;
import com.nettguru.springapp.notifications.dto.ClientNotificationResponse;
import com.nettguru.springapp.notifications.entity.ClientNotification;
import com.nettguru.springapp.notifications.repository.ClientNotificationRepository;
import com.nettguru.springapp.repository.AdminUserRepository;
import com.nettguru.springapp.repository.ClientRepository;

@Service
@Transactional
public class ClientNotificationService {

    private final ClientNotificationRepository notificationRepository;
    private final ClientRepository clientRepository;
    private final AdminUserRepository adminUserRepository;

    public ClientNotificationService(
            ClientNotificationRepository notificationRepository,
            ClientRepository clientRepository,
            AdminUserRepository adminUserRepository) {

        this.notificationRepository = notificationRepository;
        this.clientRepository = clientRepository;
        this.adminUserRepository = adminUserRepository;
    }

    // =========================================================
    // CREATE NOTIFICATION
    // =========================================================

    public ClientNotification createNotification(
            Client client,
            String notificationType,
            String title,
            String message,
            String referenceType,
            Long referenceId) {

        if (client == null || client.getId() == null) {
            throw new IllegalArgumentException(
                    "A valid client is required.");
        }

        ClientNotification notification = new ClientNotification();

        notification.setClient(client);
        notification.setNotificationType(notificationType);
        notification.setTitle(title);
        notification.setMessage(message);
        notification.setReferenceType(referenceType);
        notification.setReferenceId(referenceId);
        notification.setRead(false);

        return notificationRepository.save(notification);
    }

    // =========================================================
    // GET CLIENT NOTIFICATIONS
    // =========================================================

    @Transactional(readOnly = true)
    public List<ClientNotificationResponse> getMyNotifications(
            Authentication authentication) {

        Client client = getAuthenticatedClient(authentication);

        return notificationRepository
                .findByClientIdOrderByCreatedAtDesc(client.getId())
                .stream()
                .map(this::mapNotification)
                .toList();
    }

    // =========================================================
    // GET UNREAD NOTIFICATION COUNT
    // =========================================================

    @Transactional(readOnly = true)
    public long getUnreadCount(Authentication authentication) {

        Client client = getAuthenticatedClient(authentication);

        return notificationRepository
                .countByClientIdAndReadFalse(client.getId());
    }

    // =========================================================
    // MARK NOTIFICATION AS READ
    // =========================================================

    public ClientNotificationResponse markAsRead(
            Long notificationId,
            Authentication authentication) {

        Client client = getAuthenticatedClient(authentication);

        ClientNotification notification = notificationRepository
                .findById(notificationId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Notification not found."));

        if (!notification.getClient().getId().equals(client.getId())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You cannot access this notification.");
        }

        if (!notification.isRead()) {
            notification.setRead(true);
            notification.setReadAt(Instant.now());

            notificationRepository.save(notification);
        }

        return mapNotification(notification);
    }

    // =========================================================
    // AUTHENTICATED CLIENT
    // =========================================================

    private Client getAuthenticatedClient(
            Authentication authentication) {

        if (authentication == null
                || !authentication.isAuthenticated()
                || "anonymousUser".equals(authentication.getName())) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Authentication is required.");
        }

        AdminUser admin = adminUserRepository
                .findByEmailIgnoreCase(authentication.getName())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "User account not found."));

        if (!admin.isEnabled()
                || !"CLIENT".equalsIgnoreCase(admin.getRole())
                || authentication.getAuthorities().stream()
                        .noneMatch(authority ->
                                "ROLE_CLIENT".equals(
                                        authority.getAuthority()))) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You do not have permission to access client notifications.");
        }

        return clientRepository
                .findByEmailIgnoreCaseAndDeletedFalse(admin.getEmail())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Client record not found."));
    }

    // =========================================================
    // MAP NOTIFICATION RESPONSE
    // =========================================================

    private ClientNotificationResponse mapNotification(
            ClientNotification notification) {

        return new ClientNotificationResponse(
                notification.getId(),
                notification.getNotificationType(),
                notification.getTitle(),
                notification.getMessage(),
                notification.getReferenceType(),
                notification.getReferenceId(),
                notification.isRead(),
                notification.getCreatedAt(),
                notification.getReadAt());
    }
}
