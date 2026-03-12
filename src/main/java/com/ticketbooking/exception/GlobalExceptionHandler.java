package com.ticketbooking.exception;

import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.io.IOException;

@ControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    // Silently return 404 for missing static resources (favicon.ico, etc.) — no
    // error logging
    @ExceptionHandler(NoResourceFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public void handleNoResource(NoResourceFoundException ex,
            HttpServletResponse response) throws IOException {
        response.sendError(HttpStatus.NOT_FOUND.value());
    }

    @ExceptionHandler(SeatNotAvailableException.class)
    public String handleSeatNotAvailable(SeatNotAvailableException ex, RedirectAttributes flash) {
        log.warn("Seat conflict: {}", ex.getMessage());
        flash.addFlashAttribute("errorMessage", ex.getMessage());
        return "redirect:/events";
    }

    @ExceptionHandler(OtpExpiredException.class)
    public String handleExpiredOtp(OtpExpiredException ex, RedirectAttributes flash) {
        log.warn("OTP issue: {}", ex.getMessage());
        flash.addFlashAttribute("errorMessage", ex.getMessage());
        return "redirect:/otp-verify";
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    public String handleNotFound(ResourceNotFoundException ex, Model model) {
        log.warn("Resource not found: {}", ex.getMessage());
        model.addAttribute("message", ex.getMessage());
        return "error/404";
    }

    @ExceptionHandler(DuplicateBookingException.class)
    public String handleDuplicateBooking(DuplicateBookingException ex, RedirectAttributes flash) {
        log.warn("Duplicate booking attempt: {}", ex.getMessage());
        flash.addFlashAttribute("errorMessage", ex.getMessage());
        return "redirect:/booking/history";
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public String handleBadInput(IllegalArgumentException ex, RedirectAttributes flash) {
        log.warn("Bad input: {}", ex.getMessage());
        flash.addFlashAttribute("errorMessage", ex.getMessage());
        return "redirect:/events";
    }

    @ExceptionHandler(Exception.class)
    public String handleGenericError(Exception ex, Model model) {
        log.error("Unexpected error: {}", ex.getMessage(), ex);
        model.addAttribute("message", "Something went wrong. Please try again.");
        return "error/500";
    }
}
