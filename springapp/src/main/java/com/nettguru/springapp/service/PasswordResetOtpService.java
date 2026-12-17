
package com.nettguru.springapp.service;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.nettguru.springapp.entity.AdminUser;
import com.nettguru.springapp.entity.Client;
import com.nettguru.springapp.entity.PasswordResetOtp;
import com.nettguru.springapp.repository.AdminUserRepository;
import com.nettguru.springapp.repository.ClientRepository;
import com.nettguru.springapp.repository.PasswordResetOtpRepository;

@Service
public class PasswordResetOtpService {

    private static final int OTP_EXPIRY_MINUTES = 10;
    private static final int RESET_TOKEN_EXPIRY_MINUTES = 10;
    private static final int RESEND_COOLDOWN_SECONDS = 90;
    private static final int MAX_OTP_ATTEMPTS = 5;

    private static final SecureRandom SECURE_RANDOM =
            new SecureRandom();

    private final AdminUserRepository adminUserRepository;
    private final PasswordResetOtpRepository passwordResetOtpRepository;
    private final ClientRepository clientRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;
    private final RememberedDeviceService rememberedDeviceService;

    public PasswordResetOtpService(
            AdminUserRepository adminUserRepository,
            PasswordResetOtpRepository passwordResetOtpRepository,
            ClientRepository clientRepository,
            PasswordEncoder passwordEncoder,
            EmailService emailService,
            RememberedDeviceService rememberedDeviceService) {

        this.adminUserRepository = adminUserRepository;
        this.passwordResetOtpRepository = passwordResetOtpRepository;
        this.clientRepository = clientRepository;
        this.passwordEncoder = passwordEncoder;
        this.emailService = emailService;
        this.rememberedDeviceService = rememberedDeviceService;
    }

    // =========================================================
    // START PASSWORD RESET
    // =========================================================

    @Transactional
    public String startPasswordReset(String email) {

        if (email == null || email.isBlank()) {
            return UUID.randomUUID().toString();
        }

        String normalizedEmail = email.trim();

        String challengeToken = UUID.randomUUID().toString();

        AdminUser adminUser = adminUserRepository
                .findByEmailIgnoreCase(normalizedEmail)
                .orElse(null);

        if (adminUser == null || !adminUser.isEnabled()) {
            return challengeToken;
        }

        // Remove previous reset challenges for this account.
        passwordResetOtpRepository.deleteByAdminUser(adminUser);

        String otp = generateOtp();

        PasswordResetOtp resetOtp = new PasswordResetOtp();

        resetOtp.setAdminUser(adminUser);
        resetOtp.setChallengeToken(challengeToken);
        resetOtp.setOtpHash(passwordEncoder.encode(otp));
        resetOtp.setExpiresAt(
                LocalDateTime.now().plusMinutes(OTP_EXPIRY_MINUTES)
        );
        resetOtp.setResendAvailableAt(
                LocalDateTime.now().plusSeconds(RESEND_COOLDOWN_SECONDS)
        );
        resetOtp.setAttempts(0);
        resetOtp.setUsed(false);

        passwordResetOtpRepository.save(resetOtp);

        emailService.sendPasswordResetOtp(
                normalizedEmail,
                "NettGuru User",
                otp
        );

        return challengeToken;
    }

    // =========================================================
    // RESEND PASSWORD RESET OTP
    // =========================================================

    @Transactional
    public void resendPasswordResetOtp(String challengeToken) {

        PasswordResetOtp resetOtp =
                passwordResetOtpRepository
                        .findByChallengeTokenForUpdate(challengeToken)
                        .orElseThrow(() -> new ResponseStatusException(
                                HttpStatus.BAD_REQUEST,
                                "Invalid or expired reset request."
                        ));

        LocalDateTime now = LocalDateTime.now();

        if (resetOtp.isUsed()
                || !now.isBefore(resetOtp.getExpiresAt())) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "This reset request has expired. Please start again."
            );
        }

        if (now.isBefore(resetOtp.getResendAvailableAt())) {

            throw new ResponseStatusException(
                    HttpStatus.TOO_MANY_REQUESTS,
                    "Please wait before requesting another OTP."
            );
        }

        String otp = generateOtp();

        resetOtp.setOtpHash(passwordEncoder.encode(otp));
        resetOtp.setExpiresAt(
                now.plusMinutes(OTP_EXPIRY_MINUTES)
        );
        resetOtp.setResendAvailableAt(
                now.plusSeconds(RESEND_COOLDOWN_SECONDS)
        );
        resetOtp.setAttempts(0);

        passwordResetOtpRepository.save(resetOtp);

        emailService.sendPasswordResetOtp(
                resetOtp.getAdminUser().getEmail(),
                "NettGuru User",
                otp
        );
    }

    // =========================================================
    // VERIFY PASSWORD RESET OTP
    // =========================================================

    @Transactional
    public String verifyPasswordResetOtp(
            String challengeToken,
            String submittedOtp) {

        if (challengeToken == null
                || challengeToken.isBlank()
                || submittedOtp == null
                || submittedOtp.isBlank()) {

            return null;
        }

        PasswordResetOtp resetOtp =
                passwordResetOtpRepository
                        .findByChallengeTokenForUpdate(challengeToken)
                        .orElse(null);

        if (resetOtp == null) {
            return null;
        }

        LocalDateTime now = LocalDateTime.now();

        if (resetOtp.isUsed()
                || !now.isBefore(resetOtp.getExpiresAt())
                || resetOtp.getAttempts() >= MAX_OTP_ATTEMPTS) {

            return null;
        }

        if (!passwordEncoder.matches(
                submittedOtp.trim(),
                resetOtp.getOtpHash())) {

            resetOtp.setAttempts(resetOtp.getAttempts() + 1);

            if (resetOtp.getAttempts() >= MAX_OTP_ATTEMPTS) {
                resetOtp.setUsed(true);
            }

            passwordResetOtpRepository.save(resetOtp);

            return null;
        }

        // Mark the OTP as consumed.
        resetOtp.setUsed(true);
        resetOtp.setVerifiedAt(now);

        // Generate a separate temporary reset token.
        String resetToken = generateSecureToken();

        // Store only the BCrypt hash of the reset token.
        resetOtp.setResetTokenHash(
                passwordEncoder.encode(resetToken)
        );

        resetOtp.setResetTokenExpiresAt(
                now.plusMinutes(RESET_TOKEN_EXPIRY_MINUTES)
        );

        passwordResetOtpRepository.save(resetOtp);

        return resetToken;
    }

    // =========================================================
    // RESET PASSWORD
    // =========================================================

    @Transactional
    public boolean resetPassword(
            String challengeToken,
            String resetToken,
            String newPassword) {

        if (challengeToken == null
                || challengeToken.isBlank()
                || resetToken == null
                || resetToken.isBlank()
                || newPassword == null
                || newPassword.length() < 8
                || newPassword.length() > 72) {

            return false;
        }

        PasswordResetOtp resetOtp =
                passwordResetOtpRepository
                        .findByChallengeTokenForUpdate(challengeToken)
                        .orElse(null);

        if (resetOtp == null) {
            return false;
        }

        LocalDateTime now = LocalDateTime.now();

        if (!resetOtp.isUsed()
                || resetOtp.getVerifiedAt() == null
                || resetOtp.getResetTokenHash() == null
                || resetOtp.getResetTokenExpiresAt() == null
                || !now.isBefore(resetOtp.getResetTokenExpiresAt())) {

            return false;
        }

        if (!passwordEncoder.matches(
                resetToken,
                resetOtp.getResetTokenHash())) {

            return false;
        }

        AdminUser adminUser = resetOtp.getAdminUser();

        // Update the account password.
        adminUser.setPasswordHash(
                passwordEncoder.encode(newPassword)
        );

        // Increment security version to invalidate old sessions.
        adminUser.setSecurityVersion(
                adminUser.getSecurityVersion() + 1
        );

        adminUserRepository.save(adminUser);

        // Revoke trusted devices for CLIENT accounts.
        if ("CLIENT".equalsIgnoreCase(adminUser.getRole())) {

            Client client = clientRepository
                    .findByEmailIgnoreCaseAndDeletedFalse(
                            adminUser.getEmail()
                    )
                    .orElse(null);

            if (client != null) {
                rememberedDeviceService.revokeAllDevices(client);
            }
        }

        // Delete all reset challenges for this account.
        passwordResetOtpRepository.deleteByAdminUser(adminUser);

        return true;
    }

    // =========================================================
    // GENERATE SIX-DIGIT OTP
    // =========================================================

    private String generateOtp() {

        int otp = 100000 + SECURE_RANDOM.nextInt(900000);

        return String.valueOf(otp);
    }

    // =========================================================
    // GENERATE SECURE RESET TOKEN
    // =========================================================

    private String generateSecureToken() {

        byte[] tokenBytes = new byte[32];

        SECURE_RANDOM.nextBytes(tokenBytes);

        return Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(tokenBytes);
    }
}
