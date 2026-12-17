
package com.nettguru.springapp.controller;

import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.nettguru.springapp.dto.ChangeClientPasswordRequest;
import com.nettguru.springapp.dto.ClientAccountResponse;
import com.nettguru.springapp.dto.ClientAccountUpdateRequest;
import com.nettguru.springapp.dto.RememberedDeviceResponse;
import com.nettguru.springapp.dto.SecuritySettingsOtpRequest;
import com.nettguru.springapp.dto.SecuritySettingsOtpVerifyRequest;
import com.nettguru.springapp.entity.Client;
import com.nettguru.springapp.repository.ClientRepository;
import com.nettguru.springapp.service.ClientAccountService;
import com.nettguru.springapp.service.RememberedDeviceService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/client/account")
public class ClientAccountController {

    private static final String REMEMBERED_DEVICE_COOKIE =
            "NETTGURU_REMEMBERED_DEVICE";

    private final ClientAccountService clientAccountService;
    private final RememberedDeviceService rememberedDeviceService;
    private final ClientRepository clientRepository;

    public ClientAccountController(
            ClientAccountService clientAccountService,
            RememberedDeviceService rememberedDeviceService,
            ClientRepository clientRepository) {

        this.clientAccountService = clientAccountService;
        this.rememberedDeviceService = rememberedDeviceService;
        this.clientRepository = clientRepository;
    }

    // Get logged-in client's account details
    @GetMapping
    public ClientAccountResponse getMyAccount(
            Authentication authentication) {

        return clientAccountService.getMyAccount(authentication);
    }

    // Update logged-in client's account details
    @PutMapping
    public ClientAccountResponse updateMyAccount(
            @Valid @RequestBody ClientAccountUpdateRequest request,
            Authentication authentication) {

        return clientAccountService.updateMyAccount(
                request,
                authentication
        );
    }

    // Request OTP for enabling or disabling second-step verification
    @PostMapping("/second-step/request-otp")
    @ResponseStatus(HttpStatus.OK)
    public Map<String, String> requestSecondStepOtp(
            @Valid @RequestBody SecuritySettingsOtpRequest request,
            Authentication authentication) {

        clientAccountService.requestSecondStepOtp(
                request,
                authentication
        );

        return Map.of(
                "message",
                "A verification code has been sent to your registered email address."
        );
    }

    // Verify OTP and update second-step preference
    @PostMapping("/second-step/verify-otp")
    public ClientAccountResponse verifySecondStepOtp(
            @Valid @RequestBody SecuritySettingsOtpVerifyRequest request,
            Authentication authentication) {

        return clientAccountService.verifySecondStepOtp(
                request,
                authentication
        );
    }

    // Change logged-in client's password
    @PostMapping("/change-password")
    @ResponseStatus(HttpStatus.OK)
    public Map<String, String> changePassword(
            @Valid @RequestBody ChangeClientPasswordRequest request,
            Authentication authentication) {

        clientAccountService.changePassword(
                request,
                authentication
        );

        return Map.of(
                "message",
                "Your password has been changed successfully."
        );
    }

    // Get all active remembered devices for the logged-in client
    @GetMapping("/remembered-devices")
    public List<RememberedDeviceResponse> getRememberedDevices(
            Authentication authentication) {

        Client client = getAuthenticatedClient(authentication);

        return rememberedDeviceService.getRememberedDevices(client);
    }

    // Revoke one remembered device
    @DeleteMapping("/remembered-devices/{id}")
    public Map<String, String> revokeRememberedDevice(
            @PathVariable Long id,
            Authentication authentication,
            HttpServletRequest request,
            HttpServletResponse response) {

        Client client = getAuthenticatedClient(authentication);

        rememberedDeviceService.revokeDevice(client, id);

        clearRememberedDeviceCookieIfPresent(request, response);

        return Map.of(
                "message",
                "The remembered device has been revoked successfully."
        );
    }

    // Revoke all remembered devices
    @DeleteMapping("/remembered-devices")
    public Map<String, String> revokeAllRememberedDevices(
            Authentication authentication,
            HttpServletRequest request,
            HttpServletResponse response) {

        Client client = getAuthenticatedClient(authentication);

        rememberedDeviceService.revokeAllDevices(client);

        clearRememberedDeviceCookieIfPresent(request, response);

        return Map.of(
                "message",
                "All remembered devices have been revoked successfully."
        );
    }

    // Resolve the authenticated client's active database record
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
                    "Only clients can access remembered devices."
            );
        }

        Client client = clientRepository
                .findByEmailIgnoreCaseAndDeletedFalse(
                        authentication.getName()
                )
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

    // Remove the remembered-device cookie from the current browser
    private void clearRememberedDeviceCookieIfPresent(
            HttpServletRequest request,
            HttpServletResponse response) {

        boolean cookieExists = request.getCookies() != null
                && Arrays.stream(request.getCookies())
                        .anyMatch(cookie ->
                                REMEMBERED_DEVICE_COOKIE.equals(
                                        cookie.getName()));

        if (!cookieExists) {
            return;
        }

        ResponseCookie expiredCookie = ResponseCookie
                .from(REMEMBERED_DEVICE_COOKIE, "")
                .httpOnly(true)
                .secure(false)
                .path("/")
                .sameSite("Lax")
                .maxAge(Duration.ZERO)
                .build();

        response.addHeader(
                HttpHeaders.SET_COOKIE,
                expiredCookie.toString()
        );
    }
}
