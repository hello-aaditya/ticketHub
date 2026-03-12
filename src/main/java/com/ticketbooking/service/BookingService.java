package com.ticketbooking.service;

import com.ticketbooking.dto.BookingConfirmDto;
import com.ticketbooking.entity.Booking;
import com.ticketbooking.entity.Booking.BookingStatus;
import com.ticketbooking.entity.Seat;
import com.ticketbooking.entity.Seat.SeatStatus;
import com.ticketbooking.entity.Show;
import com.ticketbooking.entity.User;
import com.ticketbooking.exception.DuplicateBookingException;
import com.ticketbooking.exception.ResourceNotFoundException;
import com.ticketbooking.exception.SeatNotAvailableException;
import com.ticketbooking.repository.BookingRepository;
import com.ticketbooking.repository.PaymentRepository;
import com.ticketbooking.repository.SeatRepository;
import com.ticketbooking.repository.ShowRepository;
import com.ticketbooking.entity.Payment;
import com.razorpay.RazorpayClient;
import com.razorpay.RazorpayException;
import org.json.JSONObject;
import org.springframework.beans.factory.annotation.Value;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class BookingService {

    private static final Logger log = LoggerFactory.getLogger(BookingService.class);
    private static final int CANCEL_CUTOFF_HOURS = 72;
    private static final int MAX_SEATS_PER_BOOKING = 6;

    private final BookingRepository bookingRepository;
    private final SeatRepository seatRepository;
    private final SeatService seatService;
    private final ShowRepository showRepository;
    private final JavaMailSender mailSender;
    private final PdfTicketService pdfTicketService;
    private final PaymentRepository paymentRepository;

    @Value("${razorpay.key.id}")
    private String razorpayKeyId;

    @Value("${razorpay.key.secret}")
    private String razorpayKeySecret;

    public BookingService(BookingRepository bookingRepository, SeatRepository seatRepository,
            SeatService seatService, ShowRepository showRepository,
            JavaMailSender mailSender, PdfTicketService pdfTicketService, PaymentRepository paymentRepository) {
        this.bookingRepository = bookingRepository;
        this.seatRepository = seatRepository;
        this.seatService = seatService;
        this.showRepository = showRepository;
        this.mailSender = mailSender;
        this.pdfTicketService = pdfTicketService;
        this.paymentRepository = paymentRepository;
    }

    @Transactional
    public BookingConfirmDto confirmBooking(Long seatId, User currentUser) {
        Seat lockedSeat = seatRepository.findByIdWithLock(seatId)
                .orElseThrow(() -> new ResourceNotFoundException("Seat not found: " + seatId));

        if (lockedSeat.getStatus() != SeatStatus.LOCKED
                || lockedSeat.getLockedByUser() == null
                || !lockedSeat.getLockedByUser().getId().equals(currentUser.getId())) {
            throw new SeatNotAvailableException("Seat lock expired or belongs to another user.");
        }

        if (bookingRepository.existsBySeatIdAndStatus(seatId, BookingStatus.CONFIRMED)) {
            throw new DuplicateBookingException("This seat is already confirmed by another booking.");
        }

        seatService.confirmSeat(lockedSeat);

        Booking booking = new Booking();
        booking.setUser(currentUser);
        booking.setSeat(lockedSeat);
        booking.setShow(lockedSeat.getShow());
        booking.setBookedAt(LocalDateTime.now());
        booking.setStatus(BookingStatus.CONFIRMED);
        booking.setBookingRef(generateRef());

        bookingRepository.save(booking);
        log.info("Booking confirmed: {} for user {}", booking.getBookingRef(), currentUser.getEmail());

        // send confirmation email with PDF ticket attachment
        sendTicketEmail(List.of(booking), currentUser);

        return toDto(booking, currentUser);
    }

    /**
     * Confirm multiple locked seats — max 6 per call.
     * Sends ONE consolidated booking-confirmation email for all seats.
     */
    @Transactional
    public List<BookingConfirmDto> confirmBookings(List<Long> seatIds, User currentUser) {
        if (seatIds.size() > MAX_SEATS_PER_BOOKING) {
            throw new IllegalArgumentException(
                    "You can book a maximum of " + MAX_SEATS_PER_BOOKING + " seats at once.");
        }
        List<BookingConfirmDto> results = new ArrayList<>();
        List<Booking> confirmedBookings = new ArrayList<>();
        for (Long seatId : seatIds) {
            Seat lockedSeat = seatRepository.findByIdWithLock(seatId)
                    .orElseThrow(() -> new ResourceNotFoundException("Seat not found: " + seatId));
            if (lockedSeat.getStatus() != SeatStatus.LOCKED
                    || lockedSeat.getLockedByUser() == null
                    || !lockedSeat.getLockedByUser().getId().equals(currentUser.getId())) {
                throw new SeatNotAvailableException("Seat lock expired or belongs to another user.");
            }
            if (bookingRepository.existsBySeatIdAndStatus(seatId, BookingStatus.CONFIRMED)) {
                throw new DuplicateBookingException("Seat " + lockedSeat.getSeatNumber() + " already confirmed.");
            }
            seatService.confirmSeat(lockedSeat);
            Booking booking = new Booking();
            booking.setUser(currentUser);
            booking.setSeat(lockedSeat);
            booking.setShow(lockedSeat.getShow());
            booking.setBookedAt(LocalDateTime.now());
            booking.setStatus(BookingStatus.CONFIRMED);
            booking.setBookingRef(generateRef());
            bookingRepository.save(booking);
            log.info("Booking confirmed: {} for user {}", booking.getBookingRef(), currentUser.getEmail());
            confirmedBookings.add(booking);
            results.add(toDto(booking, currentUser));
        }
        // Send ONE consolidated email with PDF ticket for all seats
        sendTicketEmail(confirmedBookings, currentUser);
        return results;
    }

    /** User cancel — only allowed if show is >72 hours away. */
    @Transactional
    public void userCancelBooking(Long bookingId, User currentUser) {
        Booking booking = bookingRepository.findByIdWithDetails(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found: " + bookingId));

        if (!booking.getUser().getId().equals(currentUser.getId())) {
            throw new IllegalArgumentException("You can only cancel your own bookings.");
        }

        if (booking.getStatus() == BookingStatus.CANCELLED) {
            throw new IllegalArgumentException("Booking is already cancelled.");
        }

        // 72-hour rule: allow bypass if user is ADMIN
        long hoursUntilShow = java.time.Duration.between(
                LocalDateTime.now(), booking.getShow().getShowTime()).toHours();

        if (currentUser.getRole() != User.Role.ADMIN && hoursUntilShow <= CANCEL_CUTOFF_HOURS) {
            throw new IllegalArgumentException(
                    "Cancellation is not allowed within " + CANCEL_CUTOFF_HOURS
                            + " hours of show time. The show starts in " + hoursUntilShow + " hours.");
        }

        releaseSeatFromBooking(booking);
        processRefund(booking);
        sendCancelEmail(booking, currentUser);
        log.info("Booking {} cancelled by user {}", booking.getBookingRef(), currentUser.getEmail());
    }

    /** Admin cancel — no time restriction. */
    @Transactional
    public void cancelBooking(Long bookingId) {
        Booking booking = bookingRepository.findByIdWithDetails(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found: " + bookingId));

        if (booking.getStatus() == BookingStatus.CANCELLED) {
            throw new IllegalArgumentException("Booking is already cancelled.");
        }

        releaseSeatFromBooking(booking);
        processRefund(booking);
        sendCancelEmail(booking, booking.getUser());
        log.info("Booking {} cancelled by admin. Seat {} released.",
                booking.getBookingRef(), booking.getSeat().getSeatNumber());
    }

    /**
     * Internal helper used exclusively by force-delete flows (ShowService,
     * EventService).
     * Cancels a booking that has already been loaded with all associations (user,
     * seat, show, event).
     * Reuses releaseSeatFromBooking, processRefund, and sendCancelEmail — no
     * duplicated logic.
     */
    @Transactional
    public void cancelForForceDelete(Booking booking) {
        if (booking.getStatus() == BookingStatus.CANCELLED) {
            return; // already cancelled — skip silently
        }
        releaseSeatFromBooking(booking);
        processRefund(booking);
        sendCancelEmail(booking, booking.getUser());
        log.info("Booking {} cancelled as part of force-delete. Seat {} released.",
                booking.getBookingRef(), booking.getSeat().getSeatNumber());
    }

    private void releaseSeatFromBooking(Booking booking) {
        Seat seat = booking.getSeat();
        seat.setStatus(SeatStatus.AVAILABLE);
        seat.setLockedByUser(null);
        seat.setLockedAt(null);
        seatRepository.save(seat);

        Show show = booking.getShow();
        show.setAvailableSeats(show.getAvailableSeats() + 1);
        showRepository.save(show);

        booking.setStatus(BookingStatus.CANCELLED);
        bookingRepository.save(booking);
    }

    /** Find relevant payment and issue a partial refund via Razorpay */
    private void processRefund(Booking booking) {
        User user = booking.getUser();
        Show show = booking.getShow();
        String seatIdStr = String.valueOf(booking.getSeat().getId());

        List<Payment> payments = paymentRepository.findByUserIdAndShowIdAndStatus(
                user.getId(), show.getId(), Payment.PaymentStatus.PAID);

        String paymentIdToRefund = null;
        for (Payment payment : payments) {
            String[] seats = payment.getSeatIds().split(",");
            for (String s : seats) {
                if (s.equals(seatIdStr)) {
                    paymentIdToRefund = payment.getRazorpayPaymentId();
                    break;
                }
            }
            if (paymentIdToRefund != null)
                break;
        }

        if (paymentIdToRefund == null) {
            log.info("No matching PAID payment found for booking ref {}. Admin bypass or already refunded.",
                    booking.getBookingRef());
            return;
        }

        try {
            RazorpayClient client = new RazorpayClient(razorpayKeyId, razorpayKeySecret);
            double amountToRefund = show.getTicketPrice();
            int amountInPaise = (int) (amountToRefund * 100);

            JSONObject refundRequest = new JSONObject();
            refundRequest.put("amount", amountInPaise);
            refundRequest.put("speed", "optimum");
            // Note: Receipt can be added if needed

            client.payments.refund(paymentIdToRefund, refundRequest);
            log.info("Successfully issued partial refund of ₹{} for payment {} (booking ref {})",
                    amountToRefund, paymentIdToRefund, booking.getBookingRef());

        } catch (RazorpayException e) {
            log.error("Failed to issue Razorpay refund for booking ref {}: {}", booking.getBookingRef(), e.getMessage(),
                    e);
            // We log the error but do not throw, as the seat is already released.
            // A production system might queue failed refunds for manual retry.
        }
    }

    /** Admin: view all bookings across all users. */
    @Transactional(readOnly = true)
    public List<BookingConfirmDto> getAllBookings() {
        return bookingRepository.findAllByOrderByBookedAtDesc()
                .stream()
                .map(this::toDtoAsAdmin)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<BookingConfirmDto> getUserBookings(User currentUser) {
        return bookingRepository.findByUserOrderByBookedAtDesc(currentUser)
                .stream()
                .map(booking -> toDto(booking, currentUser))
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public BookingConfirmDto getByRef(String ref) {
        Booking booking = bookingRepository.findByBookingRef(ref)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found: " + ref));
        return toDto(booking, booking.getUser());
    }

    private BookingConfirmDto toDto(Booking booking, User currentUser) {
        Show show = booking.getShow();
        boolean isCancellable = booking.getStatus() == BookingStatus.CONFIRMED;
        if (isCancellable && currentUser.getRole() != User.Role.ADMIN) {
            isCancellable = java.time.Duration.between(LocalDateTime.now(), show.getShowTime())
                    .toHours() > CANCEL_CUTOFF_HOURS;
        }

        BookingConfirmDto dto = new BookingConfirmDto();
        dto.setBookingId(booking.getId());
        dto.setBookingRef(booking.getBookingRef());
        dto.setEventName(show.getEvent().getName());
        dto.setVenue(show.getEvent().getVenue());
        dto.setShowTime(show.getShowTime());
        dto.setSeatNumber(booking.getSeat().getSeatNumber());
        dto.setScreenName(show.getScreenName());
        dto.setTicketPrice(show.getTicketPrice());
        dto.setBookedAt(booking.getBookedAt());
        dto.setStatus(booking.getStatus());
        dto.setCancellable(isCancellable);
        return dto;
    }

    private BookingConfirmDto toDtoAsAdmin(Booking booking) {
        Show show = booking.getShow();
        BookingConfirmDto dto = new BookingConfirmDto();
        dto.setBookingId(booking.getId());
        dto.setBookingRef(booking.getBookingRef());
        dto.setEventName(show.getEvent().getName());
        dto.setVenue(show.getEvent().getVenue());
        dto.setShowTime(show.getShowTime());
        dto.setSeatNumber(booking.getSeat().getSeatNumber());
        dto.setScreenName(show.getScreenName());
        dto.setTicketPrice(show.getTicketPrice());
        dto.setBookedAt(booking.getBookedAt());
        dto.setStatus(booking.getStatus());
        dto.setCancellable(booking.getStatus() == BookingStatus.CONFIRMED); // Admin can freely cancel
        return dto;
    }

    private String generateRef() {
        return "TKT-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }

    /**
     * Sends a booking confirmation email with the PDF ticket attached.
     * Works for both single-seat and multi-seat bookings.
     */
    private void sendTicketEmail(List<Booking> bookings, User user) {
        if (bookings == null || bookings.isEmpty())
            return;
        try {
            byte[] pdfBytes = pdfTicketService.generateTicketPdf(bookings);

            Booking first = bookings.get(0);
            String eventName = first.getShow().getEvent().getName();
            int seatCount = bookings.size();
            String refs = bookings.stream().map(Booking::getBookingRef).collect(Collectors.joining(", "));

            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");

            helper.setTo(user.getEmail());
            helper.setSubject("TicketHub — " + seatCount + " Seat(s) Confirmed | " + eventName);
            helper.setText(
                    "Hi " + user.getUsername() + ",\n\n"
                            + "Congratulations! Your " + seatCount + " seat(s) have been confirmed.\n"
                            + "Please find your ticket(s) attached to this email.\n\n"
                            + "Booking Ref(s): " + refs + "\n"
                            + "Event: " + eventName + "\n\n"
                            + "Thank you for choosing TicketHub!\n"
                            + "Cancellation is allowed up to 72 hours before the show.");

            // Attach the PDF ticket
            String fileName = "TicketHub-" + first.getBookingRef() + ".pdf";
            helper.addAttachment(fileName, () -> new java.io.ByteArrayInputStream(pdfBytes));

            mailSender.send(message);
            log.info("Ticket PDF email sent to {} ({} seat(s))", user.getEmail(), seatCount);
        } catch (Exception e) {
            log.warn("Failed to send ticket PDF email to {}: {}", user.getEmail(), e.getMessage());
        }
    }

    private void sendCancelEmail(Booking booking, User user) {
        try {
            org.springframework.mail.SimpleMailMessage message = new org.springframework.mail.SimpleMailMessage();
            message.setTo(user.getEmail());
            message.setSubject("TicketHub — Booking Cancelled | " + booking.getShow().getEvent().getName());
            message.setText("Hi " + user.getUsername() + ",\n\n"
                    + "Your booking has been successfully cancelled.\n\n"
                    + "Booking Ref: " + booking.getBookingRef() + "\n"
                    + "Event: " + booking.getShow().getEvent().getName() + "\n"
                    + "Seat: " + booking.getSeat().getSeatNumber() + "\n"
                    + "Show Time: " + booking.getShow().getShowTime().toString() + "\n\n"
                    + "We hope to see you again soon!\n");
            mailSender.send(message);
            log.info("Cancellation email sent to {}", user.getEmail());
        } catch (Exception e) {
            log.warn("Failed to send cancellation email to {}: {}", user.getEmail(), e.getMessage());
        }
    }
}
