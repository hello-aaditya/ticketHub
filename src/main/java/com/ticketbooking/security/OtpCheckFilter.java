package com.ticketbooking.security;

import com.ticketbooking.entity.User;
import com.ticketbooking.repository.UserRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Set;

@Component
public class OtpCheckFilter extends OncePerRequestFilter {

    private final UserRepository userRepository;

    public OtpCheckFilter(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    // requests that are allowed before OTP is verified
    private static final Set<String> ALLOWED_PATHS = Set.of(
            "/otp-verify", "/resend-otp", "/logout",
            "/css", "/js", "/favicon.ico");

    @Override
    protected void doFilterInternal(HttpServletRequest request,
            HttpServletResponse response,
            FilterChain chain) throws ServletException, IOException {

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        String path = request.getRequestURI();

        if (auth != null && auth.isAuthenticated() && !"anonymousUser".equals(auth.getPrincipal())) {
            if (!isAllowedPath(path)) {
                String email = auth.getName();
                User currentUser = userRepository.findByEmail(email).orElse(null);

                if (currentUser != null && !currentUser.isOtpVerified()) {
                    response.sendRedirect("/otp-verify");
                    return;
                }
            }
        }

        chain.doFilter(request, response);
    }

    private boolean isAllowedPath(String path) {
        return ALLOWED_PATHS.stream().anyMatch(path::startsWith);
    }
}
