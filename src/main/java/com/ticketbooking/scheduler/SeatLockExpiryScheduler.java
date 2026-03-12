package com.ticketbooking.scheduler;

import com.ticketbooking.service.SeatService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class SeatLockExpiryScheduler {

    private static final Logger log = LoggerFactory.getLogger(SeatLockExpiryScheduler.class);

    private final SeatService seatService;

    public SeatLockExpiryScheduler(SeatService seatService) {
        this.seatService = seatService;
    }

    // runs every 60 seconds — releases seats locked for more than 15 minutes
    @Scheduled(fixedRate = 60_000)
    public void releaseExpiredSeatLocks() {
        log.debug("Scheduler running: checking for expired seat locks...");
        seatService.releaseExpiredLocks();
    }
}
