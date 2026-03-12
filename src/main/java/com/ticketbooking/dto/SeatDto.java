package com.ticketbooking.dto;

import com.ticketbooking.entity.Seat.SeatCategory;
import com.ticketbooking.entity.Seat.SeatStatus;

public class SeatDto {

    private Long id;
    private String seatNumber;
    private SeatStatus status;
    private boolean lockedByCurrentUser;
    private SeatCategory category;

    public SeatDto() {
    }

    public SeatDto(Long id, String seatNumber, SeatStatus status,
            boolean lockedByCurrentUser, SeatCategory category) {
        this.id = id;
        this.seatNumber = seatNumber;
        this.status = status;
        this.lockedByCurrentUser = lockedByCurrentUser;
        this.category = category;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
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

    public boolean isLockedByCurrentUser() {
        return lockedByCurrentUser;
    }

    public void setLockedByCurrentUser(boolean lockedByCurrentUser) {
        this.lockedByCurrentUser = lockedByCurrentUser;
    }

    public SeatCategory getCategory() {
        return category;
    }

    public void setCategory(SeatCategory category) {
        this.category = category;
    }
}
