
package com.nettguru.springapp.service;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class SecuritySettingsOtpService {

    private static final int OTP_VALIDITY_MINUTES = 10;
    private static final int RESEND_COOLDOWN_SECONDS = 90;
    private static final int MAX_ATTEMPTS = 5;

    private final SecureRandom secureRandom = new SecureRandom();

    private final ConcurrentMap<String, OtpChallenge> challenges =
            new ConcurrentHashMap<>();

    private final EmailService emailService;
    private final PasswordEncoder passwordEncoder;

    public SecuritySettingsOtpService(
            EmailService emailService,
            PasswordEncoder passwordEncoder) {

        this.emailService = emailService;
        this.passwordEncoder = passwordEncoder;
    }

    // Generate and email an OTP for a security settings change
    public synchronized void requestOtp(
            String email,
            String recipientName,
            String action) {

        validateAction(action);

        String normalizedEmail = normalizeEmail(email);
        String normalizedAction = action.toUpperCase();

        String challengeKey = createChallengeKey(
                normalizedEmail,
                normalizedAction
        );

        Instant now = Instant.now();

        OtpChallenge existingChallenge = challenges.get(challengeKey);

        if (existingChallenge != null
                && now.isBefore(existingChallenge.resendAvailableAt)) {

            throw new ResponseStatusException(
                    HttpStatus.TOO_MANY_REQUESTS,
                    "Please wait before requesting another verification code."
            );
        }

        String otp = String.format(
                "%06d",
                secureRandom.nextInt(1_000_000)
        );

        String otpHash = passwordEncoder.encode(otp);

        OtpChallenge challenge = new OtpChallenge(
                otpHash,
                normalizedAction,
                now.plusSeconds(OTP_VALIDITY_MINUTES * 60L),
                now.plusSeconds(RESEND_COOLDOWN_SECONDS)
        );

        challenges.put(challengeKey, challenge);

        try {

            emailService.sendSecuritySettingsOtp(
                    normalizedEmail,
                    recipientName,
                    otp,
                    normalizedAction
            );

        } catch (Exception exception) {

            challenges.remove(challengeKey, challenge);

            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Unable to send the verification email. Please try again."
            );
        }
    }

    // Verify the OTP submitted for a security settings change
    public synchronized void verifyOtp(
            String email,
            String action,
            String submittedOtp) {

        validateAction(action);

        String normalizedEmail = normalizeEmail(email);
        String normalizedAction = action.toUpperCase();

        if (submittedOtp == null
                || !submittedOtp.matches("\\d{6}")) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Please enter a valid six-digit verification code."
            );
        }

        String challengeKey = createChallengeKey(
                normalizedEmail,
                normalizedAction
        );

        OtpChallenge challenge = challenges.get(challengeKey);

        if (challenge == null) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "No active verification request was found. Please request a new code."
            );
        }

        Instant now = Instant.now();

        if (!now.isBefore(challenge.expiresAt)) {

            challenges.remove(challengeKey);

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Your verification code has expired. Please request a new code."
            );
        }

        if (challenge.attempts >= MAX_ATTEMPTS) {

            challenges.remove(challengeKey);

            throw new ResponseStatusException(
                    HttpStatus.TOO_MANY_REQUESTS,
                    "Too many incorrect attempts. Please request a new code."
            );
        }

        if (!passwordEncoder.matches(
                submittedOtp,
                challenge.otpHash)) {

            challenge.attempts++;

            if (challenge.attempts >= MAX_ATTEMPTS) {
                challenges.remove(challengeKey);
            }

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Incorrect verification code."
            );
        }

        // OTP is single-use
        challenges.remove(challengeKey);
    }

    // Validate the requested security action
    private void validateAction(String action) {

        if (action == null
                || (!"ENABLE".equalsIgnoreCase(action)
                && !"DISABLE".equalsIgnoreCase(action))) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid security settings action."
            );
        }
    }

    // Normalize the email address
    private String normalizeEmail(String email) {

        if (email == null || email.isBlank()) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "A valid email address is required."
            );
        }

        return email.trim().toLowerCase();
    }

    // Create a separate challenge key for each email and action
    private String createChallengeKey(
            String email,
            String action) {

        return email + ":" + action;
    }

    // Stores the details of a pending OTP challenge
    private static class OtpChallenge {

        private final String otpHash;
        @SuppressWarnings("unused")
        private final String action;
        private final Instant expiresAt;
        private final Instant resendAvailableAt;

        private int attempts;

        private OtpChallenge(
                String otpHash,
                String action,
                Instant expiresAt,
                Instant resendAvailableAt) {

            this.otpHash = otpHash;
            this.action = action;
            this.expiresAt = expiresAt;
            this.resendAvailableAt = resendAvailableAt;
            this.attempts = 0;
        }
    }
}
