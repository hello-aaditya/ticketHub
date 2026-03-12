package com.ticketbooking.service;

import com.ticketbooking.entity.OtpVerification;
import com.ticketbooking.entity.User;
import com.ticketbooking.exception.OtpExpiredException;
import com.ticketbooking.repository.OtpVerificationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;

@Service
public class OtpService {

    private static final Logger log = LoggerFactory.getLogger(OtpService.class);
    private static final int OTP_VALID_MINUTES = 5;
    private final SecureRandom random = new SecureRandom();

    private final OtpVerificationRepository otpRepository;
    private final JavaMailSender mailSender;

    public OtpService(OtpVerificationRepository otpRepository, JavaMailSender mailSender) {
        this.otpRepository = otpRepository;
        this.mailSender = mailSender;
    }

    @Transactional
    public void generateAndSendOtp(User user) {
        // discard any pending OTP before issuing a new one
        otpRepository.invalidatePreviousOtps(user);

        String code = String.format("%06d", random.nextInt(999999));

        OtpVerification otpRecord = new OtpVerification();
        otpRecord.setUser(user);
        otpRecord.setOtpCode(code);
        otpRecord.setExpiryTime(LocalDateTime.now().plusMinutes(OTP_VALID_MINUTES));
        otpRecord.setVerified(false);
        otpRepository.save(otpRecord);

        sendOtpEmail(user.getEmail(), code);
        log.info("OTP sent to {}", user.getEmail());
    }

    @Transactional
    public void verifyOtp(User user, String submittedCode) {
        OtpVerification otpRecord = otpRepository
                .findTopByUserAndVerifiedFalseOrderByCreatedAtDesc(user)
                .orElseThrow(() -> new OtpExpiredException("No active OTP found. Request a new one."));

        if (LocalDateTime.now().isAfter(otpRecord.getExpiryTime())) {
            throw new OtpExpiredException("Your OTP has expired. Request a new one.");
        }

        if (!otpRecord.getOtpCode().equals(submittedCode)) {
            throw new IllegalArgumentException("Incorrect OTP. Please try again.");
        }

        otpRecord.setVerified(true);
        otpRepository.save(otpRecord);
    }

    private void sendOtpEmail(String toEmail, String code) {
        try {
            SimpleMailMessage mail = new SimpleMailMessage();
            mail.setTo(toEmail);
            mail.setSubject("Your Ticket Booking OTP");
            mail.setText("Your one-time password is: " + code
                    + "\n\nThis OTP expires in 5 minutes.\n\nDo not share this with anyone.");
            mailSender.send(mail);
        } catch (Exception ex) {
            // log but don't fail the whole flow — user can request resend
            log.error("Failed to send OTP email to {}: {}", toEmail, ex.getMessage());
        }
    }
}
