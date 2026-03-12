package com.ticketbooking.dto;

import com.ticketbooking.entity.Booking.BookingStatus;
import java.time.LocalDateTime;

public class BookingConfirmDto {

    private Long bookingId;
    private String bookingRef;
    private String eventName;
    private String venue;
    private LocalDateTime showTime;
    private String seatNumber;
    private String screenName;
    private double ticketPrice;
    private LocalDateTime bookedAt;
    private BookingStatus status;
    private boolean cancellable;

    public BookingConfirmDto() {
    }

    public BookingConfirmDto(Long bookingId, String bookingRef, String eventName, String venue,
            LocalDateTime showTime, String seatNumber, String screenName,
            double ticketPrice, LocalDateTime bookedAt,
            BookingStatus status, boolean cancellable) {
        this.bookingId = bookingId;
        this.bookingRef = bookingRef;
        this.eventName = eventName;
        this.venue = venue;
        this.showTime = showTime;
        this.seatNumber = seatNumber;
        this.screenName = screenName;
        this.ticketPrice = ticketPrice;
        this.bookedAt = bookedAt;
        this.status = status;
        this.cancellable = cancellable;
    }

    public Long getBookingId() {
        return bookingId;
    }

    public void setBookingId(Long bookingId) {
        this.bookingId = bookingId;
    }

    public String getBookingRef() {
        return bookingRef;
    }

    public void setBookingRef(String bookingRef) {
        this.bookingRef = bookingRef;
    }

    public String getEventName() {
        return eventName;
    }

    public void setEventName(String eventName) {
        this.eventName = eventName;
    }

    public String getVenue() {
        return venue;
    }

    public void setVenue(String venue) {
        this.venue = venue;
    }

    public LocalDateTime getShowTime() {
        return showTime;
    }

    public void setShowTime(LocalDateTime showTime) {
        this.showTime = showTime;
    }

    public String getSeatNumber() {
        return seatNumber;
    }

    public void setSeatNumber(String seatNumber) {
        this.seatNumber = seatNumber;
    }

    public String getScreenName() {
        return screenName;
    }

    public void setScreenName(String screenName) {
        this.screenName = screenName;
    }

    public double getTicketPrice() {
        return ticketPrice;
    }

    public void setTicketPrice(double ticketPrice) {
        this.ticketPrice = ticketPrice;
    }

    public LocalDateTime getBookedAt() {
        return bookedAt;
    }

    public void setBookedAt(LocalDateTime bookedAt) {
        this.bookedAt = bookedAt;
    }

    public BookingStatus getStatus() {
        return status;
    }

    public void setStatus(BookingStatus status) {
        this.status = status;
    }

    public boolean isCancellable() {
        return cancellable;
    }

    public void setCancellable(boolean cancellable) {
        this.cancellable = cancellable;
    }
}
