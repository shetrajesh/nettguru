
package com.nettguru.springapp.controller;

import java.time.Duration;
import java.util.Map;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.session.ChangeSessionIdAuthenticationStrategy;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.nettguru.springapp.config.SecurityVersionFilter;
import com.nettguru.springapp.entity.AdminUser;
import com.nettguru.springapp.entity.Client;
import com.nettguru.springapp.repository.AdminUserRepository;
import com.nettguru.springapp.repository.ClientRepository;
import com.nettguru.springapp.service.LoginOtpService;
import com.nettguru.springapp.service.PasswordResetOtpService;
import com.nettguru.springapp.service.RememberedDeviceService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private static final String REMEMBERED_DEVICE_COOKIE =
            "NETTGURU_REMEMBERED_DEVICE";

    private static final int TRUST_PERIOD_DAYS = 30;

    private final AuthenticationManager authenticationManager;
    private final AdminUserRepository adminUserRepository;
    private final ClientRepository clientRepository;
    private final LoginOtpService loginOtpService;
    private final RememberedDeviceService rememberedDeviceService;
    private final PasswordResetOtpService passwordResetOtpService;

    public AuthController(
            AuthenticationManager authenticationManager,
            AdminUserRepository adminUserRepository,
            ClientRepository clientRepository,
            LoginOtpService loginOtpService,
            RememberedDeviceService rememberedDeviceService,
            PasswordResetOtpService passwordResetOtpService) {

        this.authenticationManager = authenticationManager;
        this.adminUserRepository = adminUserRepository;
        this.clientRepository = clientRepository;
        this.loginOtpService = loginOtpService;
        this.rememberedDeviceService = rememberedDeviceService;
        this.passwordResetOtpService = passwordResetOtpService;
    }

    // =========================================================
    // LOGIN
    // =========================================================

    @PostMapping("/login")
    public Map<String, Object> login(
            @RequestBody LoginRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse) {

        if (request.email() == null || request.email().isBlank()
                || request.password() == null || request.password().isBlank()) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Email and password are required."
            );
        }

        try {

            Authentication authentication =
                    authenticationManager.authenticate(
                            new UsernamePasswordAuthenticationToken(
                                    request.email().trim(),
                                    request.password()
                            )
                    );

            boolean isClient = authentication.getAuthorities()
                    .stream()
                    .anyMatch(authority ->
                            "ROLE_CLIENT".equals(authority.getAuthority()));

            if (isClient) {

                Client client = clientRepository
                        .findByEmailIgnoreCaseAndDeletedFalse(
                                authentication.getName())
                        .orElseThrow(() -> new ResponseStatusException(
                                HttpStatus.UNAUTHORIZED,
                                "Client account could not be found."
                        ));

                if (client.isSecondStepEnabled()) {

                    String rememberedToken =
                            getCookieValue(
                                    httpRequest,
                                    REMEMBERED_DEVICE_COOKIE
                            );

                    if (rememberedDeviceService.isRememberedDevice(
                            client,
                            rememberedToken)) {

                        establishAuthenticatedSession(
                                authentication,
                                httpRequest,
                                httpResponse
                        );

                        return successfulLoginResponse(authentication);
                    }

                    clearAuthenticatedSession(httpRequest);

                    String recipientName =
                            ((client.getFirstName() == null ? "" :
                                    client.getFirstName().trim())
                                    + " "
                                    + (client.getLastName() == null ? "" :
                                    client.getLastName().trim()))
                                    .trim();

                    if (recipientName.isBlank()) {
                        recipientName = client.getEmail();
                    }

                    String challengeId =
                            loginOtpService.createChallenge(
                                    authentication,
                                    recipientName
                            );

                    return Map.of(
                            "message",
                            "A login verification code has been sent to your email.",
                            "requiresOtp",
                            true,
                            "challengeId",
                            challengeId,
                            "email",
                            authentication.getName()
                    );
                }
            }

            establishAuthenticatedSession(
                    authentication,
                    httpRequest,
                    httpResponse
            );

            return successfulLoginResponse(authentication);

        } catch (org.springframework.security.core.AuthenticationException ex) {

            SecurityContextHolder.clearContext();

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Invalid email or password."
            );
        }
    }

    // =========================================================
    // LOGIN OTP
    // =========================================================

    @PostMapping("/verify-otp")
    public Map<String, Object> verifyOtp(
            @RequestBody OtpVerificationRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse) {

        Authentication authentication =
                loginOtpService.verifyOtp(
                        request.challengeId(),
                        request.otp()
                );

        boolean isClient = authentication.getAuthorities()
                .stream()
                .anyMatch(authority ->
                        "ROLE_CLIENT".equals(authority.getAuthority()));

        if (isClient && request.rememberDevice()) {

            Client client = clientRepository
                    .findByEmailIgnoreCaseAndDeletedFalse(
                            authentication.getName())
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.UNAUTHORIZED,
                            "Client account could not be found."
                    ));

            if (client.isSecondStepEnabled()) {

                String userAgent = httpRequest.getHeader("User-Agent");

                String browser = detectBrowser(userAgent);
                String operatingSystem = detectOperatingSystem(userAgent);

                String deviceName =
                        browser + " on " + operatingSystem;

                String rawToken =
                        rememberedDeviceService.rememberDevice(
                                client,
                                deviceName,
                                browser,
                                operatingSystem
                        );

                setRememberedDeviceCookie(
                        httpResponse,
                        rawToken
                );
            }
        }

        establishAuthenticatedSession(
                authentication,
                httpRequest,
                httpResponse
        );

        return successfulLoginResponse(authentication);
    }

    @PostMapping("/resend-otp")
    public Map<String, String> resendOtp(
            @RequestBody ResendOtpRequest request) {

        loginOtpService.resendOtp(request.challengeId());

        return Map.of(
                "message",
                "A new login verification code has been sent."
        );
    }

    // =========================================================
    // FORGOT PASSWORD
    // =========================================================

    @PostMapping("/forgot-password")
    public Map<String, String> forgotPassword(
            @RequestBody ForgotPasswordRequest request) {

        if (request.email() == null || request.email().isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Email is required."
            );
        }

        String challengeToken =
                passwordResetOtpService.startPasswordReset(
                        request.email()
                );

        return Map.of(
                "message",
                "If an account exists with this email, a password reset code has been sent.",
                "challengeToken",
                challengeToken
        );
    }

    // =========================================================
    // RESEND PASSWORD RESET OTP
    // =========================================================

    @PostMapping("/resend-reset-otp")
    public Map<String, String> resendResetOtp(
            @RequestBody ResendResetOtpRequest request) {

        passwordResetOtpService.resendPasswordResetOtp(
                request.challengeToken()
        );

        return Map.of(
                "message",
                "A new password reset code has been sent."
        );
    }

    // =========================================================
    // VERIFY PASSWORD RESET OTP
    // =========================================================

    @PostMapping("/verify-reset-otp")
    public Map<String, String> verifyResetOtp(
            @RequestBody VerifyResetOtpRequest request) {

        String resetToken =
                passwordResetOtpService.verifyPasswordResetOtp(
                        request.challengeToken(),
                        request.otp()
                );

        if (resetToken == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid or expired verification code."
            );
        }

        return Map.of(
                "message",
                "Verification successful. You can now reset your password.",
                "resetToken",
                resetToken
        );
    }

    // =========================================================
    // RESET PASSWORD
    // =========================================================

    @PostMapping("/reset-password")
    public Map<String, String> resetPassword(
            @RequestBody ResetPasswordRequest request) {

        if (request.newPassword() == null
                || request.confirmPassword() == null
                || !request.newPassword().equals(request.confirmPassword())) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Passwords do not match."
            );
        }

        if (request.newPassword().length() < 8
                || request.newPassword().length() > 72) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Password must contain between 8 and 72 characters."
            );
        }

        boolean successful =
                passwordResetOtpService.resetPassword(
                        request.challengeToken(),
                        request.resetToken(),
                        request.newPassword()
                );

        if (!successful) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid or expired password reset request. Please start again."
            );
        }

        return Map.of(
                "message",
                "Your password has been reset successfully. Please log in using your new password."
        );
    }

    // =========================================================
    // SUCCESSFUL LOGIN RESPONSE
    // =========================================================

    private Map<String, Object> successfulLoginResponse(
            Authentication authentication) {

        return Map.of(
                "message",
                "Login successful.",
                "email",
                authentication.getName(),
                "role",
                authentication.getAuthorities().iterator().next()
                        .getAuthority()
        );
    }

    // =========================================================
    // COOKIE HELPERS
    // =========================================================

    private String getCookieValue(
            HttpServletRequest request,
            String cookieName) {

        if (request.getCookies() == null) {
            return null;
        }

        for (jakarta.servlet.http.Cookie cookie : request.getCookies()) {

            if (cookieName.equals(cookie.getName())) {
                return cookie.getValue();
            }
        }

        return null;
    }

    private void setRememberedDeviceCookie(
            HttpServletResponse response,
            String rawToken) {

        ResponseCookie cookie = ResponseCookie
                .from(REMEMBERED_DEVICE_COOKIE, rawToken)
                .httpOnly(true)
                .secure(false)
                .path("/")
                .sameSite("Lax")
                .maxAge(Duration.ofDays(TRUST_PERIOD_DAYS))
                .build();

        response.addHeader(
                HttpHeaders.SET_COOKIE,
                cookie.toString()
        );
    }

    // =========================================================
    // BROWSER DETECTION
    // =========================================================

    private String detectBrowser(String userAgent) {

        if (userAgent == null || userAgent.isBlank()) {
            return "Unknown Browser";
        }

        String ua = userAgent.toLowerCase();

        if (ua.contains("edg/")) {
            return "Microsoft Edge";
        }

        if (ua.contains("opr/") || ua.contains("opera")) {
            return "Opera";
        }

        if (ua.contains("chrome/") && !ua.contains("chromium")) {
            return "Google Chrome";
        }

        if (ua.contains("firefox/")) {
            return "Mozilla Firefox";
        }

        if (ua.contains("safari/") && !ua.contains("chrome/")) {
            return "Safari";
        }

        return "Unknown Browser";
    }

    private String detectOperatingSystem(String userAgent) {

        if (userAgent == null || userAgent.isBlank()) {
            return "Unknown OS";
        }

        String ua = userAgent.toLowerCase();

        if (ua.contains("windows")) {
            return "Windows";
        }

        if (ua.contains("android")) {
            return "Android";
        }

        if (ua.contains("iphone") || ua.contains("ipad")
                || ua.contains("ios")) {
            return "iOS";
        }

        if (ua.contains("mac os") || ua.contains("macintosh")) {
            return "macOS";
        }

        if (ua.contains("linux")) {
            return "Linux";
        }

        return "Unknown OS";
    }

    // =========================================================
    // SESSION MANAGEMENT WITH SECURITY VERSION
    // =========================================================

    private void establishAuthenticatedSession(
            Authentication authentication,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse) {

        AdminUser adminUser = adminUserRepository
                .findByEmailIgnoreCase(authentication.getName())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Account could not be found."
                ));

        if (!adminUser.isEnabled()) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "This account is disabled."
            );
        }

        HttpSession session = httpRequest.getSession(true);

        new ChangeSessionIdAuthenticationStrategy()
                .onAuthentication(
                        authentication,
                        httpRequest,
                        httpResponse
                );

        SecurityContext context =
                SecurityContextHolder.createEmptyContext();

        context.setAuthentication(authentication);

        SecurityContextHolder.setContext(context);

        session.setAttribute(
                HttpSessionSecurityContextRepository
                        .SPRING_SECURITY_CONTEXT_KEY,
                context
        );

        // Store the current account security version in the session.
        session.setAttribute(
                SecurityVersionFilter.SESSION_SECURITY_VERSION,
                adminUser.getSecurityVersion()
        );

        // Initialize the last genuine user activity timestamp.
        session.setAttribute(
                SecurityVersionFilter.SESSION_LAST_ACTIVITY,
                System.currentTimeMillis()
        );
    }

    private void clearAuthenticatedSession(
            HttpServletRequest httpRequest) {

        SecurityContextHolder.clearContext();

        HttpSession session = httpRequest.getSession(false);

        if (session != null) {

            session.removeAttribute(
                    HttpSessionSecurityContextRepository
                            .SPRING_SECURITY_CONTEXT_KEY
            );

            session.removeAttribute(
                    SecurityVersionFilter.SESSION_SECURITY_VERSION
            );

            session.removeAttribute(
                    SecurityVersionFilter.SESSION_LAST_ACTIVITY
            );
        }
    }

    // =========================================================
    // RECORD USER ACTIVITY
    // =========================================================

    @PostMapping("/activity")
    public Map<String, String> recordActivity(
            HttpServletRequest request) {

        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null
                || !authentication.isAuthenticated()
                || "anonymousUser".equals(authentication.getName())) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Your session has expired. Please log in again."
            );
        }

        HttpSession session = request.getSession(false);

        if (session == null) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Your session has expired. Please log in again."
            );
        }

        session.setAttribute(
                SecurityVersionFilter.SESSION_LAST_ACTIVITY,
                System.currentTimeMillis()
        );

        return Map.of(
                "message",
                "Activity recorded successfully."
        );
    }

    // =========================================================
    // CURRENT USER
    // =========================================================

    @GetMapping("/me")
    public Map<String, String> currentUser() {

        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null
                || !authentication.isAuthenticated()
                || "anonymousUser".equals(authentication.getName())) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Not logged in."
            );
        }

        return Map.of(
                "email",
                authentication.getName(),
                "role",
                authentication.getAuthorities().iterator().next()
                        .getAuthority()
        );
    }

    // =========================================================
    // LOGOUT
    // =========================================================

    @PostMapping("/logout")
    public Map<String, String> logout(
            HttpServletRequest request) {

        HttpSession session = request.getSession(false);

        if (session != null) {
            session.invalidate();
        }

        SecurityContextHolder.clearContext();

        return Map.of(
                "message",
                "Logged out successfully."
        );
    }

    // =========================================================
    // CSRF
    // =========================================================

    @GetMapping("/csrf")
    public Map<String, String> csrf(
            CsrfToken csrfToken,
            HttpServletResponse response) {

        ResponseCookie cookie = ResponseCookie
                .from("XSRF-TOKEN", csrfToken.getToken())
                .httpOnly(false)
                .secure(false)
                .path("/")
                .sameSite("Lax")
                .build();

        response.addHeader(
                HttpHeaders.SET_COOKIE,
                cookie.toString()
        );

        return Map.of(
                "headerName",
                csrfToken.getHeaderName(),
                "parameterName",
                csrfToken.getParameterName(),
                "token",
                csrfToken.getToken()
        );
    }

    // =========================================================
    // REQUEST RECORDS
    // =========================================================

    public record LoginRequest(
            String email,
            String password) {
    }

    public record OtpVerificationRequest(
            String challengeId,
            String otp,
            boolean rememberDevice) {
    }

    public record ResendOtpRequest(
            String challengeId) {
    }

    public record ForgotPasswordRequest(
            String email) {
    }

    public record ResendResetOtpRequest(
            String challengeToken) {
    }

    public record VerifyResetOtpRequest(
            String challengeToken,
            String otp) {
    }

    public record ResetPasswordRequest(
            String challengeToken,
            String resetToken,
            String newPassword,
            String confirmPassword) {
    }
}
