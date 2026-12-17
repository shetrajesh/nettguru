
package com.nettguru.springapp.service;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.nettguru.springapp.dto.ChangeClientPasswordRequest;
import com.nettguru.springapp.dto.ClientAccountResponse;
import com.nettguru.springapp.dto.ClientAccountUpdateRequest;
import com.nettguru.springapp.dto.SecuritySettingsOtpRequest;
import com.nettguru.springapp.dto.SecuritySettingsOtpVerifyRequest;
import com.nettguru.springapp.entity.AdminUser;
import com.nettguru.springapp.entity.Client;
import com.nettguru.springapp.repository.AdminUserRepository;
import com.nettguru.springapp.repository.ClientRepository;

@Service
@Transactional
public class ClientAccountService {

    private final ClientRepository clientRepository;
    private final AdminUserRepository adminUserRepository;
    private final PasswordEncoder passwordEncoder;
    private final SecuritySettingsOtpService securitySettingsOtpService;
    private final RememberedDeviceService rememberedDeviceService;

    public ClientAccountService(
            ClientRepository clientRepository,
            AdminUserRepository adminUserRepository,
            PasswordEncoder passwordEncoder,
            SecuritySettingsOtpService securitySettingsOtpService,
            RememberedDeviceService rememberedDeviceService) {

        this.clientRepository = clientRepository;
        this.adminUserRepository = adminUserRepository;
        this.passwordEncoder = passwordEncoder;
        this.securitySettingsOtpService = securitySettingsOtpService;
        this.rememberedDeviceService = rememberedDeviceService;
    }

    // Get the authenticated client's account details
    @Transactional(readOnly = true)
    public ClientAccountResponse getMyAccount(
            Authentication authentication) {

        Client client = getAuthenticatedClient(authentication);

        return mapToResponse(client);
    }

    // Update the authenticated client's personal details and notification preferences
    public ClientAccountResponse updateMyAccount(
            ClientAccountUpdateRequest request,
            Authentication authentication) {

        Client client = getAuthenticatedClient(authentication);

        client.setFirstName(request.getFirstName().trim());
        client.setLastName(request.getLastName().trim());

        String mobileNumber = request.getMobileNumber();

        client.setMobileNumber(
                mobileNumber == null || mobileNumber.isBlank()
                        ? null
                        : mobileNumber.trim()
        );

        // Update notification preferences only when supplied
        if (request.getReportReadyNotification() != null) {
            client.setReportReadyNotification(
                    request.getReportReadyNotification()
            );
        }

        if (request.getDocumentRequestNotification() != null) {
            client.setDocumentRequestNotification(
                    request.getDocumentRequestNotification()
            );
        }

        Client savedClient = clientRepository.save(client);

        return mapToResponse(savedClient);
    }

    // Request an OTP to change second-step verification
    public void requestSecondStepOtp(
            SecuritySettingsOtpRequest request,
            Authentication authentication) {

        Client client = getAuthenticatedClient(authentication);

        String action = request.getAction().toUpperCase();

        if ("ENABLE".equals(action) && client.isSecondStepEnabled()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Second-step verification is already enabled."
            );
        }

        if ("DISABLE".equals(action) && !client.isSecondStepEnabled()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Second-step verification is already disabled."
            );
        }

        String recipientName =
                (client.getFirstName() + " " + client.getLastName()).trim();

        securitySettingsOtpService.requestOtp(
                client.getEmail(),
                recipientName,
                action
        );
    }

    // Verify OTP and update the second-step preference
    public ClientAccountResponse verifySecondStepOtp(
            SecuritySettingsOtpVerifyRequest request,
            Authentication authentication) {

        Client client = getAuthenticatedClient(authentication);

        String action = request.getAction().toUpperCase();

        if ("ENABLE".equals(action) && client.isSecondStepEnabled()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Second-step verification is already enabled."
            );
        }

        if ("DISABLE".equals(action) && !client.isSecondStepEnabled()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Second-step verification is already disabled."
            );
        }

        securitySettingsOtpService.verifyOtp(
                client.getEmail(),
                action,
                request.getOtp()
        );

        client.setSecondStepEnabled("ENABLE".equals(action));

        Client savedClient = clientRepository.save(client);

        // Revoke all remembered devices when Second Step is disabled
        if ("DISABLE".equals(action)) {
            rememberedDeviceService.revokeAllDevices(client);
        }

        return mapToResponse(savedClient);
    }

    // Change the authenticated client's password
    public void changePassword(
            ChangeClientPasswordRequest request,
            Authentication authentication) {

        Client client = getAuthenticatedClient(authentication);

        if (request.getNewPassword() == null
                || request.getConfirmPassword() == null
                || !request.getNewPassword().equals(
                        request.getConfirmPassword())) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "New password and confirmation do not match."
            );
        }

        if (request.getNewPassword().equals(
                request.getCurrentPassword())) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Your new password must be different from your current password."
            );
        }

        String email = authentication.getName();

        AdminUser admin = adminUserRepository
                .findByEmailIgnoreCaseAndRoleIgnoreCase(email, "CLIENT")
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Client account not found."
                ));

        if (!passwordEncoder.matches(
                request.getCurrentPassword(),
                admin.getPasswordHash())) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Your current password is incorrect."
            );
        }

        admin.setPasswordHash(
                passwordEncoder.encode(request.getNewPassword())
        );

        adminUserRepository.save(admin);

        // Revoke all remembered devices after a successful password change
        rememberedDeviceService.revokeAllDevices(client);
    }

    // Identify and validate the currently authenticated client
    private Client getAuthenticatedClient(
            Authentication authentication) {

        if (authentication == null
                || !authentication.isAuthenticated()
                || "anonymousUser".equals(authentication.getName())) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Authentication is required."
            );
        }

        boolean isClient = authentication.getAuthorities().stream()
                .anyMatch(authority ->
                        "ROLE_CLIENT".equals(authority.getAuthority()));

        if (!isClient) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Only clients can access account settings."
            );
        }

        String email = authentication.getName();

        AdminUser admin = adminUserRepository
                .findByEmailIgnoreCaseAndRoleIgnoreCase(email, "CLIENT")
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Client account not found."
                ));

        if (!admin.isEnabled()) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Your account is disabled."
            );
        }

        Client client = clientRepository
                .findByEmailIgnoreCaseAndDeletedFalse(email)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Client record not found."
                ));

        if (!"Active".equalsIgnoreCase(client.getStatus())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Your client account is not active."
            );
        }

        return client;
    }

    // Convert the client entity into an account response
    private ClientAccountResponse mapToResponse(Client client) {

        return new ClientAccountResponse(
                client.getFirstName(),
                client.getLastName(),
                client.getEmail(),
                client.getMobileNumber(),
                client.isSecondStepEnabled(),
                client.isReportReadyNotification(),
                client.isDocumentRequestNotification()
        );
    }
}
