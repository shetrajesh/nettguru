
package com.nettguru.springapp.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.nettguru.springapp.entity.Client;
import com.nettguru.springapp.entity.RememberedDevice;

public interface RememberedDeviceRepository
        extends JpaRepository<RememberedDevice, Long> {

    Optional<RememberedDevice> findByDeviceTokenHashAndClientAndRevokedFalse(
            String deviceTokenHash,
            Client client
    );

    List<RememberedDevice> findByClientAndRevokedFalseOrderByLastUsedAtDesc(
            Client client
    );

    Optional<RememberedDevice> findByIdAndClientAndRevokedFalse(
            Long id,
            Client client
    );

    void deleteByExpiresAtBefore(LocalDateTime dateTime);
}
