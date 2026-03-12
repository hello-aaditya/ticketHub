package com.ticketbooking.security;

import com.ticketbooking.entity.User;
import com.ticketbooking.repository.UserRepository;
import com.ticketbooking.service.OtpService;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;

/**
 * On successful login, immediately generates and sends an OTP to the user's
 * email, then redirects to the OTP verification page.
 * This removes the need for users to click "Resend OTP" manually.
 */
@Component
public class LoginSuccessHandler implements AuthenticationSuccessHandler {

    private static final Logger log = LoggerFactory.getLogger(LoginSuccessHandler.class);

    private final UserRepository userRepository;
    private final OtpService otpService;

    public LoginSuccessHandler(UserRepository userRepository, OtpService otpService) {
        this.userRepository = userRepository;
        this.otpService = otpService;
    }

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request,
            HttpServletResponse response,
            Authentication authentication) throws IOException, ServletException {
        String email = authentication.getName();
        User user = userRepository.findByEmail(email).orElse(null);

        if (user != null && !user.isOtpVerified()) {
            // Generate and send OTP immediately on login
            otpService.generateAndSendOtp(user);
            log.info("OTP auto-sent to {} on login", email);
        }

        response.sendRedirect(request.getContextPath() + "/otp-verify");
    }
}
