package com.ticketbooking.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "seat", uniqueConstraints = @UniqueConstraint(columnNames = { "show_id", "seat_number" }), indexes = {
        @Index(name = "idx_seat_status", columnList = "status"),
        @Index(name = "idx_seat_locked_at", columnList = "locked_at")
})
public class Seat {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "show_id", nullable = false)
    private Show show;

    @Column(name = "seat_number", nullable = false, length = 10)
    private String seatNumber;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SeatStatus status = SeatStatus.AVAILABLE;

    /**
     * Seat category for tiered pricing.
     * ROYAL → front premium rows, ELITE → middle, STANDARD → back.
     */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SeatCategory category = SeatCategory.STANDARD;

    // who locked this seat
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "locked_by_user_id")
    private User lockedByUser;

    @Column(name = "locked_at")
    private LocalDateTime lockedAt;

    public enum SeatStatus {
        AVAILABLE, LOCKED, BOOKED
    }

    public enum SeatCategory {
        ROYAL, ELITE, STANDARD;

        public String label() {
            return switch (this) {
                case ROYAL -> "👑 Royal";
                case ELITE -> "⭐ Elite";
                case STANDARD -> "🎟 Standard";
            };
        }
    }

    public Seat() {
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Show getShow() {
        return show;
    }

    public void setShow(Show show) {
        this.show = show;
    }

    public String getSeatNumber() {
        return seatNumber;
    }

    public void setSeatNumber(String seatNumber) {
        this.seatNumber = seatNumber;
    }

    public SeatStatus getStatus() {
        return status;
    }

    public void setStatus(SeatStatus status) {
        this.status = status;
    }

    public SeatCategory getCategory() {
        return category;
    }

    public void setCategory(SeatCategory category) {
        this.category = category;
    }

    public User getLockedByUser() {
        return lockedByUser;
    }

    public void setLockedByUser(User lockedByUser) {
        this.lockedByUser = lockedByUser;
    }

    public LocalDateTime getLockedAt() {
        return lockedAt;
    }

    public void setLockedAt(LocalDateTime lockedAt) {
        this.lockedAt = lockedAt;
    }
}
