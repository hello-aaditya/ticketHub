package com.ticketbooking.service;

import com.ticketbooking.dto.EventDto;
import com.ticketbooking.entity.Event;
import com.ticketbooking.entity.Show;
import com.ticketbooking.entity.User;
import com.ticketbooking.exception.ResourceNotFoundException;
import com.ticketbooking.repository.BookingRepository;
import com.ticketbooking.repository.EventRepository;
import com.ticketbooking.repository.SeatRepository;
import com.ticketbooking.repository.ShowRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class EventService {

    private static final Logger log = LoggerFactory.getLogger(EventService.class);

    private final EventRepository eventRepository;
    private final ShowRepository showRepository;
    private final SeatRepository seatRepository;
    private final BookingRepository bookingRepository;
    private final BookingService bookingService;

    public EventService(EventRepository eventRepository, ShowRepository showRepository,
            SeatRepository seatRepository, BookingRepository bookingRepository,
            BookingService bookingService) {
        this.eventRepository = eventRepository;
        this.showRepository = showRepository;
        this.seatRepository = seatRepository;
        this.bookingRepository = bookingRepository;
        this.bookingService = bookingService;
    }

    public List<Event> getAllActiveEvents() {
        return eventRepository.findByActiveTrueOrderByEventDateAsc();
    }

    public Event getById(Long id) {
        return eventRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Event not found with id: " + id));
    }

    @Transactional
    public Event createEvent(EventDto dto, User admin) {
        Event event = new Event();
        event.setName(dto.getName());
        event.setDescription(dto.getDescription());
        event.setVenue(dto.getVenue());
        event.setEventDate(dto.getEventDate());
        event.setCategory(dto.getCategory());
        event.setCreatedBy(admin);
        event.setActive(true);

        eventRepository.save(event);
        log.info("Event created: '{}' by admin {}", event.getName(), admin.getEmail());
        return event;
    }

    @Transactional
    public void deactivateEvent(Long id) {
        Event event = getById(id);
        event.setActive(false);
        eventRepository.save(event);
        log.info("Event deactivated: {}", id);
    }

    @Transactional
    public void activateEvent(Long id) {
        Event event = getById(id);
        event.setActive(true);
        eventRepository.save(event);
        log.info("Event re-activated: {}", id);
    }

    /**
     * Normal delete — safe guard.
     * Checks all shows for this event. If any show has confirmed bookings, blocks
     * deletion
     * with a clear message showing the booking count.
     * On success: deletes seats → shows → event in the correct order.
     *
     * @throws IllegalStateException if any confirmed bookings exist across all
     *                               shows
     */
    @Transactional
    public void deleteEvent(Long id) {
        Event event = getById(id);
        List<Show> shows = showRepository.findByEventOrderByShowTimeAsc(event);

        // Guard: count total confirmed bookings across all shows
        long totalConfirmed = shows.stream()
                .mapToLong(show -> bookingRepository.countConfirmedByShowId(show.getId()))
                .sum();

        if (totalConfirmed > 0) {
            throw new IllegalStateException(
                    "Cannot delete event '" + event.getName() + "': " + totalConfirmed
                            + " confirmed booking(s) exist across its shows. "
                            + "Use Force Delete to cancel all bookings and proceed.");
        }

        // Cascade: delete seats → shows → event
        for (Show show : shows) {
            seatRepository.deleteByShow(show);
            showRepository.delete(show);
        }
        eventRepository.delete(event);
        log.info("Event '{}' (id={}) deleted cleanly (no bookings).", event.getName(), id);
    }

    /**
     * Force delete — emergency.
     * Cancels all confirmed bookings across all shows (triggers Razorpay refunds +
     * emails),
     * then cascade-deletes seats → shows → event.
     */
    @Transactional
    public void forceDeleteEvent(Long id) {
        Event event = getById(id);
        List<Show> shows = showRepository.findByEventOrderByShowTimeAsc(event);

        long totalCancelled = 0;
        for (Show show : shows) {
            // Step A: Handle bookings based on whether the show is in the past or future
            var confirmedBookings = bookingRepository.findConfirmedByShowId(show.getId());
            boolean isUpcoming = show.getShowTime().isAfter(java.time.LocalDateTime.now());

            if (isUpcoming) {
                log.warn("Force-deleting UPCOMING show '{}' in event '{}'. Cancelling/Refunding {} booking(s).",
                        show.getScreenName(), event.getName(), confirmedBookings.size());
                for (var booking : confirmedBookings) {
                    bookingService.cancelForForceDelete(booking);
                    totalCancelled++;
                }
            } else {
                log.warn("Force-deleting PAST show '{}' in event '{}'. Skipping {} refunds.",
                        show.getScreenName(), event.getName(), confirmedBookings.size());
            }

            // Step B: purge all booking records for this show.
            // booking.seat_id FK → seat means bookings must be removed before seats.
            bookingRepository.deleteAllByShowId(show.getId());

            // Step C: delete seats, then the show
            seatRepository.deleteByShow(show);
            showRepository.delete(show);
        }

        eventRepository.delete(event);
        log.warn("Event '{}' (id={}) force-deleted. {} customer(s) refunded and notified.",
                event.getName(), id, totalCancelled);
    }

    /**
     * Returns total confirmed booking count across all shows of an event.
     * Used by the dashboard to populate force-delete button data attributes.
     */
    @Transactional(readOnly = true)
    public long countConfirmedBookingsForEvent(Long eventId) {
        Event event = getById(eventId);
        List<Show> shows = showRepository.findByEventOrderByShowTimeAsc(event);
        return shows.stream()
                .mapToLong(show -> bookingRepository.countConfirmedByShowId(show.getId()))
                .sum();
    }

    public List<Event> getAllEventsForAdmin() {
        return eventRepository.findAll();
    }
}
