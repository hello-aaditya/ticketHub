package com.ticketbooking.controller;

import com.ticketbooking.entity.Seat;
import com.ticketbooking.entity.User;
import com.ticketbooking.repository.BookingRepository;
import com.ticketbooking.service.SeatService;
import com.ticketbooking.service.ShowService;
import com.ticketbooking.service.UserService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

@Controller
@RequestMapping("/shows")
public class SeatController {

    private final SeatService seatService;
    private final ShowService showService;
    private final UserService userService;
    private final BookingRepository bookingRepository;

    @Value("${razorpay.key.id}")
    private String razorpayKeyId;

    public SeatController(SeatService seatService, ShowService showService,
            UserService userService, BookingRepository bookingRepository) {
        this.seatService = seatService;
        this.showService = showService;
        this.userService = userService;
        this.bookingRepository = bookingRepository;
    }

    private static final int MAX_SEATS_PER_USER_PER_SHOW = 6;

    @GetMapping("/{showId}/seats")
    public String seatGrid(@PathVariable("showId") Long showId,
            @AuthenticationPrincipal UserDetails principal,
            Model model) {
        User currentUser = userService.findByEmail(principal.getUsername());
        model.addAttribute("show", showService.getById(showId));
        model.addAttribute("seats", seatService.getSeatsForShow(showId, currentUser));

        // Multi-seat: get ALL seats locked by this user in this show
        List<Seat> lockedSeats = seatService.getLockedSeatsForUser(showId, currentUser);
        model.addAttribute("lockedSeats", lockedSeats);
        model.addAttribute("hasLockedSeats", !lockedSeats.isEmpty());

        // Count already-confirmed bookings for the 6-seat-per-show limit
        long existingBookings = bookingRepository.countConfirmedByUserAndShow(currentUser, showId);
        model.addAttribute("existingBookings", existingBookings);

        // Razorpay integration — pass key and user role to frontend
        model.addAttribute("razorpayKeyId", razorpayKeyId);
        model.addAttribute("isAdmin", currentUser.getRole() == User.Role.ADMIN);

        return "seats";
    }

    @PostMapping("/{showId}/seats/{seatId}/lock")
    public String lockSeat(@PathVariable("showId") Long showId,
            @PathVariable("seatId") Long seatId,
            @AuthenticationPrincipal UserDetails principal,
            RedirectAttributes flash) {
        User currentUser = userService.findByEmail(principal.getUsername());

        // Enforce total 6-seat limit per user per show (confirmed bookings + current
        // locks)
        long confirmedCount = bookingRepository.countConfirmedByUserAndShow(currentUser, showId);
        long lockedCount = seatService.getLockedSeatsForUser(showId, currentUser).size();
        if (confirmedCount + lockedCount >= MAX_SEATS_PER_USER_PER_SHOW) {
            flash.addFlashAttribute("errorMessage",
                    "You have already booked/locked " + (confirmedCount + lockedCount)
                            + " seats for this show. Maximum is " + MAX_SEATS_PER_USER_PER_SHOW + " seats per user.");
            return "redirect:/shows/" + showId + "/seats";
        }

        seatService.lockSeat(seatId, currentUser);
        flash.addFlashAttribute("successMessage", "Seat locked! Select more seats or confirm your booking.");
        return "redirect:/shows/" + showId + "/seats";
    }

    /** Release a lock the current user holds — enables click-to-deselect UX */
    @PostMapping("/{showId}/seats/{seatId}/unlock")
    public String unlockSeat(@PathVariable("showId") Long showId,
            @PathVariable("seatId") Long seatId,
            @AuthenticationPrincipal UserDetails principal,
            RedirectAttributes flash) {
        User currentUser = userService.findByEmail(principal.getUsername());
        seatService.unlockSeat(seatId, currentUser);
        flash.addFlashAttribute("successMessage", "Seat deselected.");
        return "redirect:/shows/" + showId + "/seats";
    }
}
