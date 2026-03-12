package com.ticketbooking.service;

import com.ticketbooking.dto.ShowDto;
import com.ticketbooking.entity.Booking;
import com.ticketbooking.entity.Event;
import com.ticketbooking.entity.Show;
import com.ticketbooking.exception.ResourceNotFoundException;
import com.ticketbooking.repository.BookingRepository;
import com.ticketbooking.repository.SeatRepository;
import com.ticketbooking.repository.ShowRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class ShowService {

    private static final Logger log = LoggerFactory.getLogger(ShowService.class);
    private static final int DEFAULT_COLS = 20;

    private final ShowRepository showRepository;
    private final EventService eventService;
    private final SeatService seatService;
    private final SeatRepository seatRepository;
    private final BookingRepository bookingRepository;
    private final BookingService bookingService;

    public ShowService(ShowRepository showRepository, EventService eventService, SeatService seatService,
            SeatRepository seatRepository, BookingRepository bookingRepository,
            @Lazy BookingService bookingService) {
        this.showRepository = showRepository;
        this.eventService = eventService;
        this.seatService = seatService;
        this.seatRepository = seatRepository;
        this.bookingRepository = bookingRepository;
        this.bookingService = bookingService;
    }

    public List<Show> getShowsForEvent(Long eventId) {
        Event event = eventService.getById(eventId);
        return showRepository.findByEventOrderByShowTimeAsc(event);
    }

    @Transactional(readOnly = true)
    public Show getById(Long id) {
        return showRepository.findByIdWithEvent(id)
                .orElseThrow(() -> new ResourceNotFoundException("Show not found with id: " + id));
    }

    @Transactional
    public Show createShow(ShowDto dto) {
        Event event = eventService.getById(dto.getEventId());

        // A show cannot be scheduled before the event's own date
        if (dto.getShowTime().toLocalDate().isBefore(event.getEventDate())) {
            throw new IllegalArgumentException(
                    "Show date (" + dto.getShowTime().toLocalDate()
                            + ") cannot be before the event date (" + event.getEventDate()
                            + "). Event \"" + event.getName() + "\" starts on " + event.getEventDate() + ".");
        }

        Show show = new Show();
        show.setEvent(event);
        show.setShowTime(dto.getShowTime());
        show.setTotalSeats(dto.getTotalSeats());
        show.setAvailableSeats(dto.getTotalSeats());
        show.setScreenName(dto.getScreenName());
        show.setTicketPrice(dto.getTicketPrice());

        showRepository.save(show);
        log.info("Show created for event '{}' at {}", event.getName(), dto.getShowTime());

        // Auto-generate seats immediately using a grid layout so the seat map is
        // visible right away.
        // Default: 20 seats per row. e.g. 400 seats → 20 rows × 20 cols (A1-A20 …
        // T1-T20).
        int total = dto.getTotalSeats();
        int cols = Math.min(DEFAULT_COLS, total); // at most DEFAULT_COLS per row
        int rows = (int) Math.ceil((double) total / cols);
        seatService.generateSeatsForShowGrid(show.getId(), rows, cols);
        log.info("Auto-generated {}×{} seat grid for show {}", rows, cols, show.getId());

        return show;
    }

    public List<Show> getAllShows() {
        return showRepository.findAllWithEvent();
    }

    /**
     * Normal delete — safe guard.
     * Blocks if the show has any CONFIRMED bookings.
     * On success: deletes all seats, then the show.
     *
     * @throws IllegalStateException if confirmed bookings exist
     */
    @Transactional
    public void deleteShow(Long showId) {
        Show show = showRepository.findById(showId)
                .orElseThrow(() -> new ResourceNotFoundException("Show not found: " + showId));

        long confirmedCount = bookingRepository.countConfirmedByShowId(showId);
        if (confirmedCount > 0) {
            throw new IllegalStateException(
                    "Cannot delete show '" + show.getScreenName() + "': " + confirmedCount
                            + " confirmed booking(s) exist. Use Force Delete to cancel them and proceed.");
        }

        seatRepository.deleteByShow(show);
        showRepository.delete(show);
        log.info("Show '{}' (id={}) deleted cleanly (no bookings).", show.getScreenName(), showId);
    }

    /**
     * Force delete — emergency.
     * Cancels all confirmed bookings (triggers Razorpay refunds + emails),
     * then deletes all seats and the show itself.
     */
    @Transactional
    public void forceDeleteShow(Long showId) {
        Show show = showRepository.findById(showId)
                .orElseThrow(() -> new ResourceNotFoundException("Show not found: " + showId));

        // Step 1: Handle bookings based on whether the show is in the past or future
        List<Booking> confirmedBookings = bookingRepository.findConfirmedByShowId(showId);
        boolean isUpcoming = show.getShowTime().isAfter(java.time.LocalDateTime.now());

        if (isUpcoming) {
            log.warn("Force-deleting UPCOMING show '{}' (id={}). Cancelling/Refunding {} confirmed booking(s).",
                    show.getScreenName(), showId, confirmedBookings.size());
            for (Booking booking : confirmedBookings) {
                bookingService.cancelForForceDelete(booking);
            }
        } else {
            log.warn("Force-deleting PAST show '{}' (id={}). Skipping refunds/emails for {} booking(s).",
                    show.getScreenName(), showId, confirmedBookings.size());
        }

        // Step 2: purge ALL booking records for this show from the DB.
        // booking.seat_id is a FK → seat, so bookings MUST be deleted before seats.
        bookingRepository.deleteAllByShowId(showId);

        // Step 3: delete all seats
        seatRepository.deleteByShow(show);

        // Step 4: delete the show
        showRepository.delete(show);
        log.warn("Show '{}' (id={}) force-deleted. {} customer(s) refunded and notified.",
                show.getScreenName(), showId, confirmedBookings.size());
    }

    /**
     * Returns the count of confirmed bookings for a show.
     * Used by the dashboard to populate force-delete button data attributes.
     */
    @Transactional(readOnly = true)
    public long countConfirmedBookings(Long showId) {
        return bookingRepository.countConfirmedByShowId(showId);
    }
}
