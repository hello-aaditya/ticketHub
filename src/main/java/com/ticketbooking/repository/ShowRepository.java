package com.ticketbooking.repository;

import com.ticketbooking.entity.Event;
import com.ticketbooking.entity.Show;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ShowRepository extends JpaRepository<Show, Long> {

    List<Show> findByEventOrderByShowTimeAsc(Event event);

    // Eagerly fetch the event to avoid LazyInitializationException in templates
    @Query("SELECT s FROM Show s JOIN FETCH s.event WHERE s.id = :id")
    Optional<Show> findByIdWithEvent(@Param("id") Long id);

    // Eagerly fetch all shows with their events (used in admin dashboard)
    @Query("SELECT s FROM Show s JOIN FETCH s.event ORDER BY s.showTime ASC")
    List<Show> findAllWithEvent();
}
