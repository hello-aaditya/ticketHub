package com.ticketbooking.security;

import com.ticketbooking.entity.Seat;
import com.ticketbooking.entity.Seat.SeatStatus;
import com.ticketbooking.entity.User;
import com.ticketbooking.repository.SeatRepository;
import com.ticketbooking.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.logout.LogoutHandler;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Releases all LOCKED seats held by the user when they log out.
 * Prevents seats from staying locked when the user leaves without deselecting.
 */
@Component
public class CustomLogoutHandler implements LogoutHandler {

    private static final Logger log = LoggerFactory.getLogger(CustomLogoutHandler.class);

    private final SeatRepository seatRepository;
    private final UserRepository userRepository;

    public CustomLogoutHandler(SeatRepository seatRepository, UserRepository userRepository) {
        this.seatRepository = seatRepository;
        this.userRepository = userRepository;
    }

    @Override
    @Transactional
    public void logout(HttpServletRequest request, HttpServletResponse response,
            Authentication authentication) {
        if (authentication == null || authentication.getName() == null) {
            return;
        }

        String email = authentication.getName();
        User user = userRepository.findByEmail(email).orElse(null);
        if (user == null) {
            return;
        }

        // Find all seats locked by this user across all shows
        List<Seat> lockedSeats = seatRepository.findByLockedByUserAndStatus(user, SeatStatus.LOCKED);

        for (Seat seat : lockedSeats) {
            seat.setStatus(SeatStatus.AVAILABLE);
            seat.setLockedByUser(null);
            seat.setLockedAt(null);
            seatRepository.save(seat);
        }

        if (!lockedSeats.isEmpty()) {
            log.info("Released {} locked seat(s) on logout for user {}", lockedSeats.size(), email);
        }

        // Reset OTP verification so user must re-verify on next login
        user.setOtpVerified(false);
        userRepository.save(user);
    }
}
