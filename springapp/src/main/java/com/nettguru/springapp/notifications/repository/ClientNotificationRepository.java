
package com.nettguru.springapp.notifications.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.nettguru.springapp.notifications.entity.ClientNotification;


public interface ClientNotificationRepository
        extends JpaRepository<ClientNotification, Long> {

    List<ClientNotification> findByClientIdOrderByCreatedAtDesc(
            Long clientId);

    List<ClientNotification> findByClientIdAndReadFalseOrderByCreatedAtDesc(
            Long clientId);

    long countByClientIdAndReadFalse(Long clientId);
}
