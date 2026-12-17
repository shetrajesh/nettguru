
package com.nettguru.springapp.service;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class LoginOtpService {

    private static final int OTP_VALIDITY_MINUTES = 10;
    private static final int RESEND_COOLDOWN_SECONDS = 90;
    private static final int MAX_ATTEMPTS = 5;

    private final SecureRandom secureRandom = new SecureRandom();

    private final ConcurrentMap<String, LoginChallenge> challenges =
            new ConcurrentHashMap<>();

    private final EmailService emailService;
    private final PasswordEncoder passwordEncoder;

    public LoginOtpService(
            EmailService emailService,
            PasswordEncoder passwordEncoder) {

        this.emailService = emailService;
        this.passwordEncoder = passwordEncoder;
    }

    public synchronized String createChallenge(
            Authentication authentication,
            String recipientName) {

        if (authentication == null
                || !authentication.isAuthenticated()) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Invalid login authentication."
            );
        }

        String email = authentication.getName()
                .trim()
                .toLowerCase();

        String challengeId = UUID.randomUUID().toString();
        Instant now = Instant.now();
        String otp = generateOtp();

        LoginChallenge challenge = new LoginChallenge(
                authentication,
                recipientName,
                passwordEncoder.encode(otp),
                now.plusSeconds(OTP_VALIDITY_MINUTES * 60L),
                now.plusSeconds(RESEND_COOLDOWN_SECONDS)
        );

        challenges.put(challengeId, challenge);

        try {
            emailService.sendLoginOtp(
                    email,
                    recipientName,
                    otp
            );
        } catch (Exception exception) {
            challenges.remove(challengeId, challenge);

            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Unable to send the login verification code. Please try again."
            );
        }

        return challengeId;
    }

    public synchronized Authentication verifyOtp(
            String challengeId,
            String submittedOtp) {

        if (challengeId == null || challengeId.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "A valid login challenge is required."
            );
        }

        if (submittedOtp == null
                || !submittedOtp.matches("\\d{6}")) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Please enter a valid six-digit verification code."
            );
        }

        LoginChallenge challenge = challenges.get(challengeId);

        if (challenge == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "No active login verification request was found. Please log in again."
            );
        }

        Instant now = Instant.now();

        if (!now.isBefore(challenge.expiresAt)) {
            challenges.remove(challengeId);

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Your login verification code has expired. Please log in again."
            );
        }

        if (challenge.attempts >= MAX_ATTEMPTS) {
            challenges.remove(challengeId);

            throw new ResponseStatusException(
                    HttpStatus.TOO_MANY_REQUESTS,
                    "Too many incorrect attempts. Please log in again."
            );
        }

        if (!passwordEncoder.matches(
                submittedOtp,
                challenge.otpHash)) {

            challenge.attempts++;

            if (challenge.attempts >= MAX_ATTEMPTS) {
                challenges.remove(challengeId);
            }

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Incorrect verification code."
            );
        }

        challenges.remove(challengeId);

        return challenge.authentication;
    }

    public synchronized void resendOtp(String challengeId) {

        if (challengeId == null || challengeId.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "A valid login challenge is required."
            );
        }

        LoginChallenge challenge = challenges.get(challengeId);

        if (challenge == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "No active login verification request was found. Please log in again."
            );
        }

        Instant now = Instant.now();

        if (!now.isBefore(challenge.expiresAt)) {
            challenges.remove(challengeId);

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Your login verification request has expired. Please log in again."
            );
        }

        if (challenge.attempts >= MAX_ATTEMPTS) {
            challenges.remove(challengeId);

            throw new ResponseStatusException(
                    HttpStatus.TOO_MANY_REQUESTS,
                    "Too many incorrect attempts. Please log in again."
            );
        }

        if (now.isBefore(challenge.resendAvailableAt)) {
            throw new ResponseStatusException(
                    HttpStatus.TOO_MANY_REQUESTS,
                    "Please wait before requesting another verification code."
            );
        }

        String otp = generateOtp();
        String newOtpHash = passwordEncoder.encode(otp);

        try {
            emailService.sendLoginOtp(
                    challenge.authentication.getName(),
                    challenge.recipientName,
                    otp
            );
        } catch (Exception exception) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Unable to resend the login verification code. Please try again."
            );
        }

        challenge.otpHash = newOtpHash;
        challenge.expiresAt =
                now.plusSeconds(OTP_VALIDITY_MINUTES * 60L);
        challenge.resendAvailableAt =
                now.plusSeconds(RESEND_COOLDOWN_SECONDS);
        challenge.attempts = 0;
    }

    private String generateOtp() {
        return String.format(
                "%06d",
                secureRandom.nextInt(1_000_000)
        );
    }

    private static class LoginChallenge {

        private final Authentication authentication;
        private final String recipientName;

        private String otpHash;
        private Instant expiresAt;
        private Instant resendAvailableAt;
        private int attempts;

        private LoginChallenge(
                Authentication authentication,
                String recipientName,
                String otpHash,
                Instant expiresAt,
                Instant resendAvailableAt) {

            this.authentication = authentication;
            this.recipientName = recipientName;
            this.otpHash = otpHash;
            this.expiresAt = expiresAt;
            this.resendAvailableAt = resendAvailableAt;
            this.attempts = 0;
        }
    }
}
