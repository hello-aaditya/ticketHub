package com.ticketbooking.repository;

import com.ticketbooking.entity.Booking;
import com.ticketbooking.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Repository
public interface BookingRepository extends JpaRepository<Booking, Long> {

        // Eagerly fetch show→event and seat to avoid LazyInitializationException in
        // toDto()
        @Query("SELECT b FROM Booking b JOIN FETCH b.show s JOIN FETCH s.event JOIN FETCH b.seat " +
                        "WHERE b.user = :user ORDER BY b.bookedAt DESC")
        List<Booking> findByUserOrderByBookedAtDesc(@Param("user") User user);

        @Query("SELECT b FROM Booking b JOIN FETCH b.show s JOIN FETCH s.event JOIN FETCH b.seat " +
                        "WHERE b.bookingRef = :ref")
        Optional<Booking> findByBookingRef(@Param("ref") String ref);

        // Admin: all bookings across all users, associations loaded
        @Query("SELECT b FROM Booking b JOIN FETCH b.user JOIN FETCH b.show s JOIN FETCH s.event JOIN FETCH b.seat " +
                        "ORDER BY b.bookedAt DESC")
        List<Booking> findAllByOrderByBookedAtDesc();

        // Cancel flow: reload single booking with all associations
        @Query("SELECT b FROM Booking b JOIN FETCH b.show s JOIN FETCH s.event JOIN FETCH b.seat JOIN FETCH b.user " +
                        "WHERE b.id = :id")
        Optional<Booking> findByIdWithDetails(@Param("id") Long id);

        boolean existsBySeatIdAndStatus(Long seatId, Booking.BookingStatus status);

        // Count confirmed bookings for a user in a specific show (for per-show seat
        // limit)
        @Query("SELECT COUNT(b) FROM Booking b WHERE b.user = :user AND b.show.id = :showId AND b.status = 'CONFIRMED'")
        long countConfirmedByUserAndShow(@Param("user") User user, @Param("showId") Long showId);

        // Count all confirmed bookings for a show (used in normal-delete guard)
        @Query("SELECT COUNT(b) FROM Booking b WHERE b.show.id = :showId AND b.status = 'CONFIRMED'")
        long countConfirmedByShowId(@Param("showId") Long showId);

        // Fetch confirmed bookings for a show (used in force-delete cascade)
        @Query("SELECT b FROM Booking b JOIN FETCH b.user JOIN FETCH b.seat JOIN FETCH b.show s JOIN FETCH s.event " +
                        "WHERE b.show.id = :showId AND b.status = 'CONFIRMED'")
        List<Booking> findConfirmedByShowId(@Param("showId") Long showId);

        // Bulk-delete ALL booking records for a show.
        // Called in force-delete AFTER cancel emails/refunds are done, BEFORE seat
        // deletion.
        // Required because booking.seat_id FK would otherwise block seat deletion.
        @Modifying
        @Transactional
        @Query("DELETE FROM Booking b WHERE b.show.id = :showId")
        void deleteAllByShowId(@Param("showId") Long showId);
}
