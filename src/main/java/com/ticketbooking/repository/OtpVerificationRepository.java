package com.ticketbooking.repository;

import com.ticketbooking.entity.OtpVerification;
import com.ticketbooking.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface OtpVerificationRepository extends JpaRepository<OtpVerification, Long> {

    // get the latest unverified OTP for this user
    Optional<OtpVerification> findTopByUserAndVerifiedFalseOrderByCreatedAtDesc(User user);

    // mark all previous OTPs for this user as stale before issuing a new one
    @Modifying
    @Query("UPDATE OtpVerification o SET o.verified = true WHERE o.user = :user AND o.verified = false")
    void invalidatePreviousOtps(@Param("user") User user);
}
