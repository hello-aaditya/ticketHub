package com.ticketbooking.repository;

import com.ticketbooking.entity.Seat;
import com.ticketbooking.entity.Seat.SeatStatus;
import com.ticketbooking.entity.Show;
import com.ticketbooking.entity.User;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface SeatRepository extends JpaRepository<Seat, Long> {

    List<Seat> findByShowOrderBySeatNumberAsc(Show show);

    // lock seat row at DB level before status check
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM Seat s WHERE s.id = :id")
    Optional<Seat> findByIdWithLock(@Param("id") Long id);

    // for the scheduler — find stale locks
    @Query("SELECT s FROM Seat s WHERE s.status = 'LOCKED' AND s.lockedAt < :cutoff")
    List<Seat> findExpiredLocks(@Param("cutoff") LocalDateTime cutoff);

    List<Seat> findByShowAndStatus(Show show, SeatStatus status);

    // get all seats currently locked by a user in a show (supports multi-seat)
    List<Seat> findByShowAndLockedByUserAndStatus(Show show, User user, SeatStatus status);

    // find ALL seats locked by a user across all shows (for logout cleanup)
    List<Seat> findByLockedByUserAndStatus(User user, SeatStatus status);

    // delete all seats for a show (used before show/event deletion)
    void deleteByShow(Show show);
}
