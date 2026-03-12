package com.ticketbooking.controller;

import com.ticketbooking.dto.EventDto;
import com.ticketbooking.dto.ShowDto;
import com.ticketbooking.entity.Show;
import com.ticketbooking.entity.User;
import com.ticketbooking.service.BookingService;
import com.ticketbooking.service.EventService;
import com.ticketbooking.service.SeatService;
import com.ticketbooking.service.ShowService;
import com.ticketbooking.service.UserService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {

    private final EventService eventService;
    private final ShowService showService;
    private final SeatService seatService;
    private final UserService userService;
    private final BookingService bookingService;

    public AdminController(EventService eventService, ShowService showService, SeatService seatService,
            UserService userService, BookingService bookingService) {
        this.eventService = eventService;
        this.showService = showService;
        this.seatService = seatService;
        this.userService = userService;
        this.bookingService = bookingService;
    }

    @GetMapping("/dashboard")
    public String dashboard(Model model) {
        var events = eventService.getAllEventsForAdmin();
        var allShows = showService.getAllShows();

        // Build booking-count maps so the template can show counts on Force Delete
        // buttons
        java.util.Map<Long, Long> confirmedPerEvent = new java.util.HashMap<>();
        for (var event : events) {
            confirmedPerEvent.put(event.getId(), eventService.countConfirmedBookingsForEvent(event.getId()));
        }
        java.util.Map<Long, Long> confirmedPerShow = new java.util.HashMap<>();
        for (var show : allShows) {
            confirmedPerShow.put(show.getId(), showService.countConfirmedBookings(show.getId()));
        }

        model.addAttribute("events", events);
        model.addAttribute("allShows", allShows);
        model.addAttribute("confirmedPerEvent", confirmedPerEvent);
        model.addAttribute("confirmedPerShow", confirmedPerShow);
        return "admin/dashboard";
    }

    // --- Booking management ---

    @GetMapping("/bookings")
    public String allBookings(Model model) {
        model.addAttribute("bookings", bookingService.getAllBookings());
        return "admin/bookings";
    }

    @PostMapping("/bookings/{bookingId}/cancel")
    public String cancelBooking(@PathVariable("bookingId") Long bookingId,
            RedirectAttributes flash) {
        bookingService.cancelBooking(bookingId);
        flash.addFlashAttribute("successMessage", "Booking cancelled and seat released.");
        return "redirect:/admin/bookings";
    }

    // --- Event management ---

    @GetMapping("/events/new")
    public String showCreateEventForm(Model model) {
        model.addAttribute("eventForm", new EventDto());
        return "admin/create-event";
    }

    @PostMapping("/events/new")
    public String createEvent(@Valid @ModelAttribute("eventForm") EventDto eventForm,
            BindingResult errors,
            @AuthenticationPrincipal UserDetails principal,
            RedirectAttributes flash) {
        if (errors.hasErrors()) {
            return "admin/create-event";
        }
        User admin = userService.findByEmail(principal.getUsername());
        eventService.createEvent(eventForm, admin);
        flash.addFlashAttribute("successMessage", "Event created successfully.");
        return "redirect:/admin/dashboard";
    }

    @PostMapping("/events/{id}/deactivate")
    public String deactivateEvent(@PathVariable("id") Long id, RedirectAttributes flash) {
        eventService.deactivateEvent(id);
        flash.addFlashAttribute("successMessage", "Event deactivated (hidden from users).");
        return "redirect:/admin/dashboard";
    }

    @PostMapping("/events/{id}/activate")
    public String activateEvent(@PathVariable("id") Long id, RedirectAttributes flash) {
        eventService.activateEvent(id);
        flash.addFlashAttribute("successMessage", "Event re-activated and visible to users.");
        return "redirect:/admin/dashboard";
    }

    @PostMapping("/events/{id}/delete")
    public String deleteEvent(@PathVariable("id") Long id, RedirectAttributes flash) {
        try {
            eventService.deleteEvent(id);
            flash.addFlashAttribute("successMessage", "Event permanently deleted.");
        } catch (IllegalStateException e) {
            // Service layer gives a clear message with booking count
            flash.addFlashAttribute("errorMessage", e.getMessage());
        } catch (Exception e) {
            flash.addFlashAttribute("errorMessage", "Delete failed: " + e.getMessage());
        }
        return "redirect:/admin/dashboard";
    }

    /**
     * Force-delete an event: cancels all bookings (refunds + emails), then deletes.
     */
    @PostMapping("/events/{id}/force-delete")
    public String forceDeleteEvent(@PathVariable("id") Long id,
            @RequestParam("confirmation") String confirmation,
            RedirectAttributes flash) {
        if (!"DELETE".equals(confirmation)) {
            flash.addFlashAttribute("errorMessage",
                    "Force delete cancelled: you must type DELETE exactly to confirm.");
            return "redirect:/admin/dashboard";
        }
        try {
            eventService.forceDeleteEvent(id);
            flash.addFlashAttribute("successMessage",
                    "Event force-deleted. All affected customers have been refunded and notified by email.");
        } catch (Exception e) {
            flash.addFlashAttribute("errorMessage", "Force delete failed: " + e.getMessage());
        }
        return "redirect:/admin/dashboard";
    }

    // --- Show management ---

    @GetMapping("/shows/new")
    public String showCreateShowForm(Model model) {
        model.addAttribute("showForm", new ShowDto());
        model.addAttribute("events", eventService.getAllEventsForAdmin());
        return "admin/create-show";
    }

    @PostMapping("/shows/new")
    public String createShow(@Valid @ModelAttribute("showForm") ShowDto showForm,
            BindingResult errors,
            Model model,
            RedirectAttributes flash) {
        if (errors.hasErrors()) {
            model.addAttribute("events", eventService.getAllEventsForAdmin());
            return "admin/create-show";
        }
        try {
            Show newShow = showService.createShow(showForm);
            flash.addFlashAttribute("successMessage",
                    "Show created and seats auto-generated! You can review or regenerate the seat layout here.");
            return "redirect:/admin/shows/" + newShow.getId() + "/seats";
        } catch (IllegalArgumentException ex) {
            model.addAttribute("errorMessage", ex.getMessage());
            model.addAttribute("events", eventService.getAllEventsForAdmin());
            return "admin/create-show";
        }
    }

    @PostMapping("/shows/{showId}/delete")
    public String deleteShow(@PathVariable("showId") Long showId, RedirectAttributes flash) {
        try {
            showService.deleteShow(showId);
            flash.addFlashAttribute("successMessage", "Show deleted successfully.");
        } catch (IllegalStateException e) {
            flash.addFlashAttribute("errorMessage", e.getMessage());
        } catch (Exception e) {
            flash.addFlashAttribute("errorMessage", "Delete failed: " + e.getMessage());
        }
        return "redirect:/admin/dashboard";
    }

    /**
     * Force-delete a show: cancels all bookings (refunds + emails), then deletes.
     */
    @PostMapping("/shows/{showId}/force-delete")
    public String forceDeleteShow(@PathVariable("showId") Long showId,
            @RequestParam("confirmation") String confirmation,
            RedirectAttributes flash) {
        if (!"DELETE".equals(confirmation)) {
            flash.addFlashAttribute("errorMessage",
                    "Force delete cancelled: you must type DELETE exactly to confirm.");
            return "redirect:/admin/dashboard";
        }
        try {
            showService.forceDeleteShow(showId);
            flash.addFlashAttribute("successMessage",
                    "Show force-deleted. All affected customers have been refunded and notified by email.");
        } catch (Exception e) {
            flash.addFlashAttribute("errorMessage", "Force delete failed: " + e.getMessage());
        }
        return "redirect:/admin/dashboard";
    }

    // --- Seat management ---

    @GetMapping("/shows/{showId}/seats")
    public String manageSeatsList(@PathVariable("showId") Long showId, Model model,
            @AuthenticationPrincipal UserDetails principal) {
        User admin = userService.findByEmail(principal.getUsername());
        model.addAttribute("show", showService.getById(showId));
        model.addAttribute("seats", seatService.getSeatsForShow(showId, admin));
        return "admin/manage-seats";
    }

    @PostMapping("/shows/{showId}/generate-seats")
    public String generateSeats(@PathVariable("showId") Long showId, RedirectAttributes flash) {
        seatService.generateSeatsForShow(showId);
        flash.addFlashAttribute("successMessage", "Seats generated successfully.");
        return "redirect:/admin/shows/" + showId + "/seats";
    }

    @PostMapping("/shows/{showId}/generate-seats-grid")
    public String generateSeatsGrid(@PathVariable("showId") Long showId,
            @RequestParam("rows") int rows,
            @RequestParam("cols") int cols,
            RedirectAttributes flash) {
        if (rows <= 0 || cols <= 0 || rows > 26 || cols > 100) {
            flash.addFlashAttribute("errorMessage",
                    "Invalid grid: rows must be 1-26 (A-Z), columns must be 1-100.");
            return "redirect:/admin/shows/" + showId + "/seats";
        }
        seatService.generateSeatsForShowGrid(showId, rows, cols);
        flash.addFlashAttribute("successMessage",
                rows + " rows × " + cols + " cols = " + (rows * cols) + " seats generated.");
        return "redirect:/admin/shows/" + showId + "/seats";
    }

    @PostMapping("/seats/{seatId}/reserve")
    public String adminReserveSeat(@PathVariable("seatId") Long seatId,
            @AuthenticationPrincipal UserDetails principal,
            RedirectAttributes flash) {
        User admin = userService.findByEmail(principal.getUsername());
        seatService.adminReserveSeat(seatId, admin);
        flash.addFlashAttribute("successMessage", "Seat manually reserved.");
        return "redirect:/admin/dashboard";
    }
}
