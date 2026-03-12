package com.ticketbooking.service;

import com.ticketbooking.dto.SeatDto;
import com.ticketbooking.entity.Booking;
import com.ticketbooking.entity.Seat;
import com.ticketbooking.entity.Seat.SeatStatus;
import com.ticketbooking.entity.Show;
import com.ticketbooking.entity.User;
import com.ticketbooking.exception.ResourceNotFoundException;
import com.ticketbooking.exception.SeatNotAvailableException;
import com.ticketbooking.repository.BookingRepository;
import com.ticketbooking.repository.SeatRepository;
import com.ticketbooking.repository.ShowRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Service
public class SeatService {

    private static final Logger log = LoggerFactory.getLogger(SeatService.class);

    private final SeatRepository seatRepository;
    private final ShowRepository showRepository;
    private final BookingRepository bookingRepository;

    public SeatService(SeatRepository seatRepository, ShowRepository showRepository,
            BookingRepository bookingRepository) {
        this.seatRepository = seatRepository;
        this.showRepository = showRepository;
        this.bookingRepository = bookingRepository;
    }

    /**
     * Natural seat order: row letter first, then numeric column (A1, A2, A10, B1,
     * B2…)
     */
    private static final Comparator<Seat> SEAT_ORDER = Comparator
            .comparing((Seat s) -> s.getSeatNumber().substring(0, 1)) // row letter
            .thenComparingInt(s -> {
                try {
                    return Integer.parseInt(s.getSeatNumber().substring(1));
                } catch (NumberFormatException e) {
                    return 0;
                }
            });

    @Transactional(readOnly = true)
    public List<SeatDto> getSeatsForShow(Long showId, User currentUser) {
        Show show = showRepository.findById(showId)
                .orElseThrow(() -> new ResourceNotFoundException("Show not found: " + showId));

        List<Seat> seats = seatRepository.findByShowOrderBySeatNumberAsc(show);
        // Re-sort numerically (DB sorts lexicographically: A10 < A2)
        seats.sort(SEAT_ORDER);

        List<SeatDto> result = new ArrayList<>();
        for (Seat seat : seats) {
            boolean mine = seat.getLockedByUser() != null
                    && seat.getLockedByUser().getId().equals(currentUser.getId());
            SeatDto dto = new SeatDto();
            dto.setId(seat.getId());
            dto.setSeatNumber(seat.getSeatNumber());
            dto.setStatus(seat.getStatus());
            dto.setLockedByCurrentUser(mine);
            dto.setCategory(seat.getCategory());
            result.add(dto);
        }
        return result;
    }

    // lock seat before proceeding to payment (multi-seat allowed)
    @Transactional
    public Seat lockSeat(Long seatId, User currentUser) {
        Seat selectedSeat = seatRepository.findByIdWithLock(seatId)
                .orElseThrow(() -> new ResourceNotFoundException("Seat not found: " + seatId));

        if (selectedSeat.getStatus() != SeatStatus.AVAILABLE) {
            throw new SeatNotAvailableException(
                    "Seat " + selectedSeat.getSeatNumber() + " is no longer available.");
        }

        selectedSeat.setStatus(SeatStatus.LOCKED);
        selectedSeat.setLockedByUser(currentUser);
        selectedSeat.setLockedAt(LocalDateTime.now());

        seatRepository.save(selectedSeat);
        log.info("Seat {} locked by user {}", selectedSeat.getSeatNumber(), currentUser.getEmail());
        return selectedSeat;
    }

    /** Release a seat lock held by the current user (click-to-deselect). */
    @Transactional
    public void unlockSeat(Long seatId, User currentUser) {
        Seat seat = seatRepository.findByIdWithLock(seatId)
                .orElseThrow(() -> new ResourceNotFoundException("Seat not found: " + seatId));

        if (seat.getStatus() != SeatStatus.LOCKED
                || seat.getLockedByUser() == null
                || !seat.getLockedByUser().getId().equals(currentUser.getId())) {
            throw new SeatNotAvailableException("You don't hold a lock on this seat.");
        }

        seat.setStatus(SeatStatus.AVAILABLE);
        seat.setLockedByUser(null);
        seat.setLockedAt(null);
        seatRepository.save(seat);
        log.info("Seat {} unlocked (deselected) by user {}", seat.getSeatNumber(), currentUser.getEmail());
    }

    // called by booking service on confirmation
    @Transactional
    public void confirmSeat(Seat seat) {
        seat.setStatus(SeatStatus.BOOKED);
        seatRepository.save(seat);

        // decrement available seat count
        Show show = seat.getShow();
        show.setAvailableSeats(show.getAvailableSeats() - 1);
        showRepository.save(show);
    }

    // called by admin to manually reserve a seat — creates a Booking record
    @Transactional
    public void adminReserveSeat(Long seatId, User admin) {
        Seat seat = seatRepository.findByIdWithLock(seatId)
                .orElseThrow(() -> new ResourceNotFoundException("Seat not found: " + seatId));

        if (seat.getStatus() != SeatStatus.AVAILABLE) {
            throw new SeatNotAvailableException("Seat is not available for manual reservation.");
        }

        seat.setStatus(SeatStatus.BOOKED);
        seatRepository.save(seat);

        Show show = seat.getShow();
        show.setAvailableSeats(show.getAvailableSeats() - 1);
        showRepository.save(show);

        // Create a Booking record so admin can see/cancel it from the admin bookings
        // panel
        Booking booking = new Booking();
        booking.setUser(admin);
        booking.setSeat(seat);
        booking.setShow(show);
        booking.setBookedAt(java.time.LocalDateTime.now());
        booking.setStatus(Booking.BookingStatus.CONFIRMED);
        booking.setBookingRef("ADM-" + java.util.UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        bookingRepository.save(booking);

        log.info("Admin {} manually reserved seat {} (ref: {})",
                admin.getEmail(), seat.getSeatNumber(), booking.getBookingRef());
    }

    // called by the scheduler to clean up expired locks
    @Transactional
    public void releaseExpiredLocks() {
        LocalDateTime cutoff = LocalDateTime.now().minusMinutes(15);
        List<Seat> expiredLocks = seatRepository.findExpiredLocks(cutoff);

        for (Seat staleSeat : expiredLocks) {
            staleSeat.setStatus(SeatStatus.AVAILABLE);
            staleSeat.setLockedByUser(null);
            staleSeat.setLockedAt(null);
            seatRepository.save(staleSeat);
            log.debug("Released expired lock on seat {}", staleSeat.getSeatNumber());
        }

        if (!expiredLocks.isEmpty()) {
            log.info("Scheduler released {} expired seat locks", expiredLocks.size());
        }
    }

    @Transactional
    public void generateSeatsForShow(Long showId) {
        generateSeatsInternal(showId, 0, 0);
    }

    /**
     * Generate seats in a row × column grid layout.
     * rows=3, cols=10 → A1..A10, B1..B10, C1..C10
     * If rows or cols is 0, falls back to simple A1..AN numbering from totalSeats.
     */
    @Transactional
    public void generateSeatsForShowGrid(Long showId, int rows, int cols) {
        generateSeatsInternal(showId, rows, cols);
    }

    private void generateSeatsInternal(Long showId, int rows, int cols) {
        Show show = showRepository.findById(showId)
                .orElseThrow(() -> new ResourceNotFoundException("Show not found: " + showId));

        // remove any previously generated seats before re-generating
        List<Seat> existing = seatRepository.findByShowOrderBySeatNumberAsc(show);
        seatRepository.deleteAllInBatch(existing);

        List<Seat> newSeats = new ArrayList<>();

        if (rows > 0 && cols > 0) {
            // Grid layout: row A = ROYAL, rows B-C = ELITE, rest = STANDARD
            for (int r = 0; r < rows; r++) {
                char rowLabel = (char) ('A' + r);
                Seat.SeatCategory cat = (r == 0) ? Seat.SeatCategory.ROYAL
                        : (r <= 2) ? Seat.SeatCategory.ELITE
                                : Seat.SeatCategory.STANDARD;
                for (int c = 1; c <= cols; c++) {
                    Seat seat = new Seat();
                    seat.setShow(show);
                    seat.setSeatNumber(rowLabel + String.valueOf(c));
                    seat.setStatus(SeatStatus.AVAILABLE);
                    seat.setCategory(cat);
                    newSeats.add(seat);
                }
            }
            int total = rows * cols;
            show.setTotalSeats(total);
            show.setAvailableSeats(total);
            showRepository.save(show);
        } else {
            // Simple sequential: first 20% ROYAL, next 30% ELITE, rest STANDARD
            int total = show.getTotalSeats();
            int royalEnd = Math.max(1, total / 5);
            int eliteEnd = royalEnd + Math.max(1, (total * 3) / 10);
            for (int i = 1; i <= total; i++) {
                Seat.SeatCategory cat = (i <= royalEnd) ? Seat.SeatCategory.ROYAL
                        : (i <= eliteEnd) ? Seat.SeatCategory.ELITE
                                : Seat.SeatCategory.STANDARD;
                Seat seat = new Seat();
                seat.setShow(show);
                seat.setSeatNumber(String.format("A%d", i));
                seat.setStatus(SeatStatus.AVAILABLE);
                seat.setCategory(cat);
                newSeats.add(seat);
            }
        }

        seatRepository.saveAll(newSeats);
        log.info("Generated {} seats for show {} (ROYAL/ELITE/STANDARD categories applied)", newSeats.size(), showId);
    }

    @Transactional(readOnly = true)
    public List<Seat> getLockedSeatsForUser(Long showId, User currentUser) {
        Show show = showRepository.findById(showId)
                .orElseThrow(() -> new ResourceNotFoundException("Show not found: " + showId));
        return seatRepository.findByShowAndLockedByUserAndStatus(show, currentUser, SeatStatus.LOCKED);
    }
}
