package com.ticketbooking.controller;

import com.ticketbooking.dto.BookingConfirmDto;
import com.ticketbooking.entity.User;
import com.ticketbooking.service.BookingService;
import com.ticketbooking.service.UserService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

@Controller
@RequestMapping("/booking")
public class BookingController {

    private final BookingService bookingService;
    private final UserService userService;

    public BookingController(BookingService bookingService, UserService userService) {
        this.bookingService = bookingService;
        this.userService = userService;
    }

    /**
     * Confirm one or more locked seats in a single submission.
     * seatIds is a list of seat IDs (multi-select from the seats page).
     */
    @PostMapping("/confirm")
    public String confirmBooking(@RequestParam("seatId") List<Long> seatIds,
            @AuthenticationPrincipal UserDetails principal,
            RedirectAttributes flash) {
        User currentUser = userService.findByEmail(principal.getUsername());
        List<BookingConfirmDto> confirmed = bookingService.confirmBookings(seatIds, currentUser);
        flash.addFlashAttribute("bookings", confirmed);
        // redirect to history page showing all new bookings
        return "redirect:/booking/confirmation";
    }

    @GetMapping("/confirmation")
    public String bookingConfirmation(Model model) {
        // bookings flash attribute is already in model via RedirectAttributes
        return "booking-confirm";
    }

    @GetMapping("/success/{ref}")
    public String bookingSuccess(@PathVariable("ref") String ref, Model model) {
        model.addAttribute("booking", bookingService.getByRef(ref));
        return "booking-confirm-single";
    }

    @GetMapping("/history")
    public String bookingHistory(@AuthenticationPrincipal UserDetails principal, Model model) {
        User currentUser = userService.findByEmail(principal.getUsername());
        model.addAttribute("bookings", bookingService.getUserBookings(currentUser));
        return "booking-history";
    }

    /**
     * User cancel — only allowed if show is >72 hours away.
     */
    @PostMapping("/{bookingId}/cancel")
    public String userCancelBooking(@PathVariable("bookingId") Long bookingId,
            @AuthenticationPrincipal UserDetails principal,
            RedirectAttributes flash) {
        User currentUser = userService.findByEmail(principal.getUsername());
        try {
            bookingService.userCancelBooking(bookingId, currentUser);
            flash.addFlashAttribute("successMessage", "Booking cancelled successfully. Seat has been released.");
        } catch (IllegalArgumentException ex) {
            flash.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/booking/history";
    }
}
