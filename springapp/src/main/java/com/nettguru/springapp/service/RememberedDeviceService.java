
package com.nettguru.springapp.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.nettguru.springapp.dto.RememberedDeviceResponse;
import com.nettguru.springapp.entity.Client;
import com.nettguru.springapp.entity.RememberedDevice;
import com.nettguru.springapp.repository.RememberedDeviceRepository;

@Service
@Transactional
public class RememberedDeviceService {

    private static final int TRUST_PERIOD_DAYS = 30;
    private static final int TOKEN_BYTE_LENGTH = 32;

    private static final SecureRandom SECURE_RANDOM =
            new SecureRandom();

    private final RememberedDeviceRepository rememberedDeviceRepository;

    public RememberedDeviceService(
            RememberedDeviceRepository rememberedDeviceRepository) {

        this.rememberedDeviceRepository = rememberedDeviceRepository;
    }

    // Register a device after successful login OTP verification
    public String rememberDevice(
            Client client,
            String deviceName,
            String browser,
            String operatingSystem) {

        if (client == null || client.getId() == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "A valid client is required."
            );
        }

        if (!client.isSecondStepEnabled()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Second-step verification must be enabled to remember a device."
            );
        }

        String rawToken = generateSecureToken();

        RememberedDevice device = new RememberedDevice();

        device.setClient(client);
        device.setDeviceTokenHash(hashToken(rawToken));
        device.setDeviceName(limitLength(deviceName, 150));
        device.setBrowser(limitLength(browser, 100));
        device.setOperatingSystem(limitLength(operatingSystem, 100));
        device.setCreatedAt(LocalDateTime.now());
        device.setExpiresAt(
                LocalDateTime.now().plusDays(TRUST_PERIOD_DAYS)
        );
        device.setLastUsedAt(LocalDateTime.now());
        device.setRevoked(false);

        rememberedDeviceRepository.save(device);

        return rawToken;
    }

    // Validate a remembered device during client login
    public boolean isRememberedDevice(
            Client client,
            String rawToken) {

        if (client == null
                || !client.isSecondStepEnabled()
                || rawToken == null
                || rawToken.isBlank()) {

            return false;
        }

        String tokenHash = hashToken(rawToken);

        return rememberedDeviceRepository
                .findByDeviceTokenHashAndClientAndRevokedFalse(
                        tokenHash,
                        client
                )
                .filter(device ->
                        LocalDateTime.now().isBefore(device.getExpiresAt()))
                .map(device -> {
                    device.setLastUsedAt(LocalDateTime.now());
                    rememberedDeviceRepository.save(device);
                    return true;
                })
                .orElse(false);
    }

    // Get active remembered devices as safe response DTOs
    @Transactional(readOnly = true)
    public List<RememberedDeviceResponse> getRememberedDevices(
            Client client) {

        LocalDateTime now = LocalDateTime.now();

        return rememberedDeviceRepository
                .findByClientAndRevokedFalseOrderByLastUsedAtDesc(client)
                .stream()
                .filter(device -> now.isBefore(device.getExpiresAt()))
                .map(this::mapToResponse)
                .toList();
    }

    // Revoke one remembered device belonging to the client
    public void revokeDevice(Client client, Long deviceId) {

        RememberedDevice device = rememberedDeviceRepository
                .findByIdAndClientAndRevokedFalse(deviceId, client)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Remembered device not found."
                ));

        device.setRevoked(true);

        rememberedDeviceRepository.save(device);
    }

    // Revoke every remembered device belonging to the client
    public void revokeAllDevices(Client client) {

        List<RememberedDevice> devices =
                rememberedDeviceRepository
                        .findByClientAndRevokedFalseOrderByLastUsedAtDesc(
                                client
                        );

        for (RememberedDevice device : devices) {
            device.setRevoked(true);
        }

        rememberedDeviceRepository.saveAll(devices);
    }

    // Convert entity into a safe response DTO
    private RememberedDeviceResponse mapToResponse(
            RememberedDevice device) {

        return new RememberedDeviceResponse(
                device.getId(),
                device.getDeviceName(),
                device.getBrowser(),
                device.getOperatingSystem(),
                device.getCreatedAt(),
                device.getExpiresAt(),
                device.getLastUsedAt()
        );
    }

    // Generate a cryptographically secure 256-bit token
    private String generateSecureToken() {

        byte[] tokenBytes = new byte[TOKEN_BYTE_LENGTH];

        SECURE_RANDOM.nextBytes(tokenBytes);

        return Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(tokenBytes);
    }

    // Store only the SHA-256 hash of the device token
    private String hashToken(String rawToken) {

        try {
            MessageDigest digest =
                    MessageDigest.getInstance("SHA-256");

            byte[] hash = digest.digest(
                    rawToken.getBytes(StandardCharsets.UTF_8)
            );

            return Base64.getEncoder().encodeToString(hash);

        } catch (NoSuchAlgorithmException exception) {

            throw new IllegalStateException(
                    "SHA-256 algorithm is not available.",
                    exception
            );
        }
    }

    // Prevent device metadata from exceeding database column lengths
    private String limitLength(String value, int maxLength) {

        if (value == null || value.isBlank()) {
            return null;
        }

        String trimmed = value.trim();

        return trimmed.length() > maxLength
                ? trimmed.substring(0, maxLength)
                : trimmed;
    }
}
