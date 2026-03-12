package com.ticketbooking.controller;

import com.razorpay.Order;
import com.razorpay.RazorpayClient;
import com.razorpay.RazorpayException;
import com.razorpay.Utils;
import com.ticketbooking.dto.BookingConfirmDto;
import com.ticketbooking.entity.Payment;
import com.ticketbooking.entity.Show;
import com.ticketbooking.entity.User;
import com.ticketbooking.repository.PaymentRepository;
import com.ticketbooking.service.BookingService;
import com.ticketbooking.service.ShowService;
import com.ticketbooking.service.UserService;
import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.*;
import java.util.stream.Collectors;

/**
 * REST controller for Razorpay payment integration.
 * Admin users bypass payment entirely — their bookings are confirmed without
 * charge.
 */
@RestController
@RequestMapping("/payment")
public class PaymentController {

    private static final Logger log = LoggerFactory.getLogger(PaymentController.class);

    @Value("${razorpay.key.id}")
    private String razorpayKeyId;

    @Value("${razorpay.key.secret}")
    private String razorpayKeySecret;

    private final UserService userService;
    private final ShowService showService;
    private final BookingService bookingService;
    private final PaymentRepository paymentRepository;

    public PaymentController(UserService userService,
            ShowService showService, BookingService bookingService,
            PaymentRepository paymentRepository) {
        this.userService = userService;
        this.showService = showService;
        this.bookingService = bookingService;
        this.paymentRepository = paymentRepository;
    }

    /**
     * Create a Razorpay Order for the given seat IDs.
     * If the user is an ADMIN, returns adminBypass=true — no payment needed.
     */
    @PostMapping("/create-order")
    public ResponseEntity<Map<String, Object>> createOrder(
            @RequestParam("seatId") List<Long> seatIds,
            @RequestParam("showId") Long showId,
            @AuthenticationPrincipal UserDetails principal) {

        User currentUser = userService.findByEmail(principal.getUsername());
        Map<String, Object> response = new HashMap<>();

        // ── Admin Bypass ────────────────────────────────────────
        if (currentUser.getRole() == User.Role.ADMIN) {
            log.info("Admin {} bypasses payment — confirming {} seats directly.",
                    currentUser.getEmail(), seatIds.size());
            List<BookingConfirmDto> confirmed = bookingService.confirmBookings(seatIds, currentUser);
            response.put("adminBypass", true);
            response.put("bookingRefs", confirmed.stream()
                    .map(BookingConfirmDto::getBookingRef).collect(Collectors.toList()));
            return ResponseEntity.ok(response);
        }

        // ── Normal User — create Razorpay Order ─────────────────
        Show show = showService.getById(showId);
        double totalAmount = show.getTicketPrice() * seatIds.size();
        int amountInPaise = (int) (totalAmount * 100); // Razorpay expects amount in paise

        try {
            RazorpayClient client = new RazorpayClient(razorpayKeyId, razorpayKeySecret);

            JSONObject orderRequest = new JSONObject();
            orderRequest.put("amount", amountInPaise);
            orderRequest.put("currency", "INR");
            orderRequest.put("receipt", "TH-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
            orderRequest.put("payment_capture", 1); // auto-capture

            Order razorpayOrder = client.orders.create(orderRequest);
            String orderId = razorpayOrder.get("id");

            // Persist the order for verification later
            Payment payment = new Payment();
            payment.setRazorpayOrderId(orderId);
            payment.setAmount(totalAmount);
            payment.setUser(currentUser);
            payment.setShowId(showId);
            payment.setSeatIds(seatIds.stream().map(String::valueOf).collect(Collectors.joining(",")));
            payment.setStatus(Payment.PaymentStatus.CREATED);
            paymentRepository.save(payment);

            response.put("adminBypass", false);
            response.put("orderId", orderId);
            response.put("amount", amountInPaise);
            response.put("currency", "INR");
            response.put("keyId", razorpayKeyId);
            response.put("userName", currentUser.getUsername());
            response.put("userEmail", currentUser.getEmail());
            response.put("eventName", show.getEvent().getName());

            log.info("Razorpay order created: {} for ₹{} ({} seats)",
                    orderId, totalAmount, seatIds.size());

            return ResponseEntity.ok(response);
        } catch (RazorpayException e) {
            log.error("Razorpay order creation failed: {}", e.getMessage(), e);
            response.put("error", "Payment initialization failed. Please try again.");
            return ResponseEntity.internalServerError().body(response);
        }
    }

    /**
     * Verify Razorpay payment signature and finalize the booking.
     */
    @PostMapping("/verify")
    public ResponseEntity<Map<String, Object>> verifyPayment(
            @RequestParam("razorpay_order_id") String orderId,
            @RequestParam("razorpay_payment_id") String paymentId,
            @RequestParam("razorpay_signature") String signature,
            @AuthenticationPrincipal UserDetails principal) {

        User currentUser = userService.findByEmail(principal.getUsername());
        Map<String, Object> response = new HashMap<>();

        // 1. Find the persisted payment record
        Payment payment = paymentRepository.findByRazorpayOrderId(orderId).orElse(null);
        if (payment == null) {
            response.put("error", "Order not found.");
            return ResponseEntity.badRequest().body(response);
        }

        // 2. Verify signature
        try {
            JSONObject attributes = new JSONObject();
            attributes.put("razorpay_order_id", orderId);
            attributes.put("razorpay_payment_id", paymentId);
            attributes.put("razorpay_signature", signature);

            boolean isValid = Utils.verifyPaymentSignature(attributes, razorpayKeySecret);
            if (!isValid) {
                payment.setStatus(Payment.PaymentStatus.FAILED);
                paymentRepository.save(payment);
                response.put("error", "Payment verification failed — invalid signature.");
                return ResponseEntity.badRequest().body(response);
            }
        } catch (RazorpayException e) {
            log.error("Signature verification error: {}", e.getMessage(), e);
            payment.setStatus(Payment.PaymentStatus.FAILED);
            paymentRepository.save(payment);
            response.put("error", "Payment verification error.");
            return ResponseEntity.internalServerError().body(response);
        }

        // 3. Signature valid — update payment record
        payment.setRazorpayPaymentId(paymentId);
        payment.setRazorpaySignature(signature);
        payment.setStatus(Payment.PaymentStatus.PAID);
        paymentRepository.save(payment);

        // 4. Confirm bookings
        List<Long> seatIds = Arrays.stream(payment.getSeatIds().split(","))
                .map(Long::valueOf)
                .collect(Collectors.toList());

        List<BookingConfirmDto> confirmed = bookingService.confirmBookings(seatIds, currentUser);

        response.put("success", true);
        response.put("bookingRefs", confirmed.stream()
                .map(BookingConfirmDto::getBookingRef).collect(Collectors.toList()));

        log.info("Payment verified & booking confirmed. Order: {}, Payment: {}", orderId, paymentId);

        return ResponseEntity.ok(response);
    }
}
