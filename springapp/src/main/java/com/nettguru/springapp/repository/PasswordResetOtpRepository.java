
package com.nettguru.springapp.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.nettguru.springapp.entity.AdminUser;
import com.nettguru.springapp.entity.PasswordResetOtp;

import jakarta.persistence.LockModeType;

public interface PasswordResetOtpRepository
        extends JpaRepository<PasswordResetOtp, Long> {

    Optional<PasswordResetOtp>
            findTopByAdminUser_IdAndUsedFalseOrderByCreatedAtDesc(
                    Long adminUserId
            );

    List<PasswordResetOtp> findByAdminUserAndUsedFalse(
            AdminUser adminUser
    );

    void deleteByAdminUser(AdminUser adminUser);

    // Retrieve and lock a challenge while it is being verified or consumed.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT p
            FROM PasswordResetOtp p
            WHERE p.challengeToken = :challengeToken
            """)
    Optional<PasswordResetOtp> findByChallengeTokenForUpdate(
            @Param("challengeToken") String challengeToken
    );
}
