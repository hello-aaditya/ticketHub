# API & Endpoint Documentation
## TicketHub — Ticket Booking System
**Version:** 1.0 | **Updated:** March 2026

All MVC endpoints return Thymeleaf-rendered HTML views (server-side rendering).  
Payment endpoints (`/payment/*`) are REST endpoints returning JSON.  
CSRF tokens are required for all POST requests (automatically included by Thymeleaf forms and passed as `X-CSRF-TOKEN` header in AJAX calls).

---

## Public Endpoints (No Authentication)

| Method | URL       | Description      |
|--------|-----------|------------------|
| GET    | `/`       | Home / landing page |
| GET    | `/signup` | Show signup form  |
| POST   | `/signup` | Register new user |
| GET    | `/login`  | Show login form   |
| POST   | `/login`  | Authenticate user (OTP auto-sent on success) |

---

## Authenticated Endpoints (USER + ADMIN)

| Method | URL                                    | Description                                      |
|--------|----------------------------------------|--------------------------------------------------|
| GET    | `/otp-verify`                          | Show OTP verification form                       |
| POST   | `/otp-verify`                          | Verify OTP code                                  |
| POST   | `/resend-otp`                          | Resend OTP to email (invalidates previous codes) |
| GET    | `/events`                              | List all active events                           |
| GET    | `/events/{id}/shows`                   | List shows for an event                          |
| GET    | `/shows/{showId}/seats`                | Seat grid for a show (colour-coded)              |
| POST   | `/shows/{showId}/seats/{id}/lock`      | Lock an available seat (pessimistic, 15-min hold)|
| POST   | `/shows/{showId}/seats/{id}/unlock`    | Release a locked seat (click-to-deselect)        |
| GET    | `/booking/confirmation`                | Booking confirmation page (flash-scoped data)    |
| GET    | `/booking/success/{ref}`               | Single booking success page by reference         |
| GET    | `/booking/history`                     | User's booking history with cancel option        |
| POST   | `/booking/{bookingId}/cancel`          | Cancel a confirmed booking (72h rule for users)  |
| POST   | `/logout`                              | Log out, invalidate session, release all locks   |

---

## Payment Endpoints (REST/JSON — USER only, Admin bypassed)

| Method | URL                    | Description                                              |
|--------|------------------------|----------------------------------------------------------|
| POST   | `/payment/create-order` | Creates a Razorpay order; returns `adminBypass:true` for ADMIN role |
| POST   | `/payment/verify`       | Verifies Razorpay signature and confirms booking         |

### POST `/payment/create-order`
**Request Params:** `seatId` (List\<Long\>), `showId` (Long)  
**Response (User):**
```json
{
  "adminBypass": false,
  "orderId": "order_xyz",
  "amount": 52500,
  "currency": "INR",
  "keyId": "rzp_test_xxx",
  "userName": "John",
  "userEmail": "john@example.com",
  "eventName": "Rock Concert"
}
```
**Response (Admin):**
```json
{
  "adminBypass": true,
  "bookingRefs": ["TKT-ABCD1234"]
}
```

### POST `/payment/verify`
**Request Params:** `razorpay_order_id`, `razorpay_payment_id`, `razorpay_signature`  
**Response:**
```json
{ "success": true, "bookingRefs": ["TKT-ABCD1234"] }
```

---

## Admin Endpoints (ADMIN role only)

| Method | URL                                         | Description                                                     |
|--------|---------------------------------------------|-----------------------------------------------------------------|
| GET    | `/admin/dashboard`                          | Admin dashboard — events table, shows table, booking counts     |
| GET    | `/admin/events/new`                         | Create event form                                               |
| POST   | `/admin/events/new`                         | Submit new event                                                |
| POST   | `/admin/events/{id}/deactivate`             | Soft-delete an event (hidden from public)                       |
| POST   | `/admin/events/{id}/activate`               | Re-activate a deactivated event                                 |
| POST   | `/admin/events/{id}/delete`                 | **Normal delete** — blocked if confirmed bookings exist         |
| POST   | `/admin/events/{id}/force-delete`           | **Force delete** — cascade cancel + refund + delete everything  |
| GET    | `/admin/shows/new`                          | Create show form                                                |
| POST   | `/admin/shows/new`                          | Submit new show (auto-generates seat grid)                      |
| POST   | `/admin/shows/{showId}/delete`              | **Normal delete** — blocked if confirmed bookings exist         |
| POST   | `/admin/shows/{showId}/force-delete`        | **Force delete** — cascade cancel + refund + delete everything  |
| GET    | `/admin/shows/{showId}/seats`               | Admin seat management view                                      |
| POST   | `/admin/shows/{showId}/seats/generate-grid` | Regenerate seat grid with custom rows × columns                 |
| POST   | `/admin/seats/{seatId}/reserve`             | Manually reserve a seat (no payment)                            |
| GET    | `/admin/bookings`                           | View all bookings across all users                              |
| POST   | `/admin/bookings/{id}/cancel`               | Cancel any booking (no time restriction)                        |

### Force Delete Flow
Force delete requires a `confirmation` form parameter with the exact value `"DELETE"`.

**For upcoming shows:** All confirmed bookings are cancelled, Razorpay refunds are issued, and cancellation emails are sent to customers.

**For past shows:** Bookings are purged from the database without triggering refunds or emails (users already attended).

**Cascade order:** Cancel bookings → Delete booking records → Delete seats → Delete show → (Delete event if event-level).

---

## Request Parameters

### POST `/signup`
| Field           | Type   | Validation                    |
|-----------------|--------|-------------------------------|
| username        | String | Required, 3–80 chars          |
| email           | String | Required, valid email         |
| password        | String | Required, min 6 chars         |
| confirmPassword | String | Required, must match password |

### POST `/otp-verify`
| Field   | Type   | Validation        |
|---------|--------|-------------------|
| otpCode | String | Required, 6 chars |

### POST `/admin/events/new`
| Field       | Type      | Validation            |
|-------------|-----------|-----------------------|
| name        | String    | Required              |
| category    | String    | Required              |
| venue       | String    | Required              |
| eventDate   | LocalDate | Required, future date |
| description | String    | Optional              |

### POST `/admin/shows/new`
| Field       | Type          | Validation |
|-------------|---------------|------------|
| eventId     | Long          | Required   |
| showTime    | LocalDateTime | Required   |
| screenName  | String        | Required   |
| totalSeats  | int           | Min 1      |
| ticketPrice | double        | Positive   |

### POST `/booking/{bookingId}/cancel`
- User can only cancel if show is more than **72 hours** away.
- Admin can cancel any booking without time restriction.
- If a Razorpay payment exists for the cancelled seat, a **partial refund** is automatically issued.
- Admin-bypass bookings have no payment record — refund is skipped automatically.

### POST `/admin/events/{id}/force-delete` and `/admin/shows/{showId}/force-delete`
| Field        | Type   | Validation                       |
|--------------|--------|----------------------------------|
| confirmation | String | Must be exactly `"DELETE"`       |
