/**
 * payment.js — Razorpay Checkout Integration for TicketHub
 *
 * Reads configuration from window.seatConfig (injected by Thymeleaf):
 *   - showId, isAdmin, razorpayKeyId, csrfToken, ticketPrice
 *
 * Admin users bypass Razorpay entirely — their bookings are confirmed without charge.
 */

function initiatePayment() {
    var btn = document.getElementById('payBtn');
    var spinner = document.getElementById('paySpinner');
    var config = window.seatConfig;

    // Collect seat IDs from hidden form
    var seatInputs = document.querySelectorAll('#confirmForm input[name="seatId"]');
    var seatIds = [];
    seatInputs.forEach(function (input) {
        seatIds.push(input.value);
    });

    if (seatIds.length === 0) {
        alert('No locked seats found. Please select seats first.');
        return;
    }

    btn.disabled = true;
    btn.textContent = 'Processing…';
    if (spinner) spinner.style.display = 'block';

    // Build form data for the create-order endpoint
    var formData = new URLSearchParams();
    seatIds.forEach(function (id) {
        formData.append('seatId', id);
    });
    formData.append('showId', config.showId);

    // Call backend to create Razorpay order (or get admin bypass)
    fetch('/payment/create-order', {
        method: 'POST',
        headers: {
            'Content-Type': 'application/x-www-form-urlencoded',
            'X-CSRF-TOKEN': config.csrfToken
        },
        body: formData.toString()
    })
        .then(function (resp) { return resp.json(); })
        .then(function (data) {
            if (data.error) {
                alert(data.error);
                resetButton(btn, spinner, config.isAdmin);
                return;
            }

            // ── Admin Bypass ────────────────────────────────
            if (data.adminBypass === true) {
                // Admin: booking is already confirmed server-side
                window.location.href = '/booking/confirmation';
                return;
            }

            // ── Normal User: open Razorpay Checkout ─────────
            var options = {
                key: data.keyId,
                amount: data.amount,
                currency: data.currency,
                name: 'TicketHub',
                description: data.eventName + ' — ' + seatIds.length + ' seat(s)',
                order_id: data.orderId,
                prefill: {
                    name: data.userName,
                    email: data.userEmail
                },
                theme: {
                    color: '#ff6a00'
                },
                handler: function (response) {
                    // Payment successful — verify on backend
                    verifyPayment(response, config.csrfToken, btn, spinner, config.isAdmin);
                },
                modal: {
                    ondismiss: function () {
                        // User closed the Razorpay modal without paying
                        resetButton(btn, spinner, config.isAdmin);
                    }
                }
            };

            var rzp = new Razorpay(options);
            rzp.on('payment.failed', function (resp) {
                alert('Payment failed: ' + resp.error.description);
                resetButton(btn, spinner, config.isAdmin);
            });
            rzp.open();
        })
        .catch(function (err) {
            console.error('Payment init error:', err);
            alert('Something went wrong. Please try again.');
            resetButton(btn, spinner, config.isAdmin);
        });
}

function verifyPayment(response, csrfToken, btn, spinner, isAdmin) {
    var formData = new URLSearchParams();
    formData.append('razorpay_order_id', response.razorpay_order_id);
    formData.append('razorpay_payment_id', response.razorpay_payment_id);
    formData.append('razorpay_signature', response.razorpay_signature);

    fetch('/payment/verify', {
        method: 'POST',
        headers: {
            'Content-Type': 'application/x-www-form-urlencoded',
            'X-CSRF-TOKEN': csrfToken
        },
        body: formData.toString()
    })
        .then(function (resp) { return resp.json(); })
        .then(function (data) {
            if (data.success) {
                // Booking confirmed after payment — redirect
                window.location.href = '/booking/confirmation';
            } else {
                alert(data.error || 'Payment verification failed.');
                resetButton(btn, spinner, isAdmin);
            }
        })
        .catch(function (err) {
            console.error('Verify error:', err);
            alert('Payment verification failed. Contact support.');
            resetButton(btn, spinner, isAdmin);
        });
}

function resetButton(btn, spinner, isAdmin) {
    btn.disabled = false;
    btn.innerHTML = isAdmin
        ? '<i class="bi bi-check-circle me-1"></i> Confirm Booking (No Payment)'
        : '<i class="bi bi-credit-card me-1"></i> Proceed to Pay';
    if (spinner) spinner.style.display = 'none';
}
