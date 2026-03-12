package com.ticketbooking.service;

import com.ticketbooking.dto.UserSignupDto;
import com.ticketbooking.entity.User;
import com.ticketbooking.exception.ResourceNotFoundException;
import com.ticketbooking.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {

    private static final Logger log = LoggerFactory.getLogger(UserService.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final OtpService otpService;

    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder, OtpService otpService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.otpService = otpService;
    }

    @Transactional
    public User registerNewUser(UserSignupDto signupData) {
        if (userRepository.existsByEmail(signupData.getEmail())) {
            throw new IllegalArgumentException("An account with this email already exists.");
        }
        if (userRepository.existsByUsername(signupData.getUsername())) {
            throw new IllegalArgumentException("This username is already taken.");
        }
        if (!signupData.getPassword().equals(signupData.getConfirmPassword())) {
            throw new IllegalArgumentException("Passwords do not match.");
        }

        User newUser = new User();
        newUser.setUsername(signupData.getUsername());
        newUser.setEmail(signupData.getEmail());
        newUser.setPassword(passwordEncoder.encode(signupData.getPassword()));
        newUser.setRole(User.Role.USER);
        newUser.setOtpVerified(false);

        userRepository.save(newUser);
        log.info("New user registered: {}", newUser.getEmail());

        // send OTP immediately after signup
        otpService.generateAndSendOtp(newUser);

        return newUser;
    }

    public User findByEmail(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + email));
    }

    @Transactional
    public void markOtpVerified(User user) {
        user.setOtpVerified(true);
        userRepository.save(user);
    }
}
