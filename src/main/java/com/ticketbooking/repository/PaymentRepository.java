package com.ticketbooking.repository;

import com.ticketbooking.entity.Payment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PaymentRepository extends JpaRepository<Payment, Long> {

    Optional<Payment> findByRazorpayOrderId(String razorpayOrderId);

    List<Payment> findByUserIdAndShowIdAndStatus(Long userId, Long showId, Payment.PaymentStatus status);
}
