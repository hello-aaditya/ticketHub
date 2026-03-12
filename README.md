# TicketHub — Online Ticket Booking System

> A full-stack Spring Boot web application for event ticket booking with real-time pessimistic seat locking, Razorpay payment integration, OTP-based two-factor authentication, and PDF ticket delivery via email.

---

## Table of Contents

1. [Project Overview](#-1-project-overview)
2. [Features](#-2-features)
3. [Tech Stack](#-3-tech-stack)
4. [Screenshots](#-4-screenshots)
5. [System Diagrams](#-5-system-diagrams)
6. [Project Structure](#-6-project-structure)
7. [Setup & Installation](#%EF%B8%8F-7-setup--installation)
8. [How to Run After Cloning](#-8-how-to-run-after-cloning)
9. [Docker Deployment](#-9-docker-deployment)
10. [Configuration](#-10-configuration)
11. [Database Schema](#%EF%B8%8F-11-database-schema)
12. [API Reference](#-12-api-reference)
13. [Key Design Decisions](#-13-key-design-decisions)
14. [Testing](#-14-testing)
15. [Known Limitations & Future Scope](#-15-known-limitations--future-scope)
16. [Documentation](#-16-documentation)

---

## 1. Project Overview

TicketHub is a ticket booking platform built with Spring Boot. Users can browse events, select seats with real-time database locking, pay through Razorpay, and receive PDF tickets via email. Admins manage the full event lifecycle — from creating events and shows to handling seat grids, bookings, and emergency deletions with automated refunds.

The application uses session-based authentication with mandatory OTP verification on every login. Seat reservations are protected by database-level pessimistic locks to prevent double-booking under concurrent access. Payments are processed through Razorpay with server-side HMAC-SHA256 signature verification.

| | |
|---|---|
| **GitHub Repo** | [github.com/hello-aaditya/ticketHub](https://github.com/hello-aaditya/ticketHub) |
| **PDF Docs** | [assets/docs/TicketHub_Documentation.pdf](assets/docs/TicketHub_Documentation.pdf) |
| **Live Demo** | Not hosted — runs locally on port `8080` |
| **Java Version** | Java 17+ |
| **Status** |  Fully functional (local) |

---

## 2. Features

### User Features

- OTP-verified login (6-digit code, 5-minute expiry, auto-sent on login)
- Browse and filter events by name, category, or date
- Colour-coded seat grid showing Available, Locked, and Booked states
- Pessimistic seat locking with a 15-minute hold (`SELECT ... FOR UPDATE`)
- Up to 6 seats per user per show
- Razorpay payment with HMAC-SHA256 signature verification
- PDF ticket emailed as attachment after booking confirmation
- Booking history with CONFIRMED and CANCELLED status tracking
- Self-service cancellation allowed more than 72 hours before show time
- Automatic full refund via Razorpay on cancellation

### Admin Features

- Create, deactivate, and re-activate events
- Normal delete (blocked if confirmed bookings exist) and force delete (cancels all bookings, issues refunds, then cascade-deletes everything)
- Create shows with auto-generated seat grids (tiered as Royal, Elite, Standard)
- Regenerate seat grids with custom rows × columns
- Reserve seats directly on behalf of customers without payment
- View all bookings across all users
- Cancel any booking without the 72-hour restriction

---

## 3. Tech Stack

| Layer          | Technology                             |
|----------------|----------------------------------------|
| Backend        | Spring Boot 3.2, Java 17+             |
| Frontend       | Thymeleaf, Bootstrap 5.3              |
| Database       | MariaDB                               |
| ORM            | Spring Data JPA (Hibernate 6.4)       |
| Security       | Spring Security, BCrypt, Sessions     |
| Payment        | Razorpay Java SDK                     |
| Email          | JavaMailSender (Gmail SMTP)           |
| PDF Generation | OpenPDF (LibrePDF)                    |
| Scheduler      | Spring `@Scheduled`                   |
| Build Tool     | Maven (with Maven Wrapper)            |
| Config         | spring-dotenv (`.env` file support)   |

---

## 4. Screenshots

### Authentication Flow

![Home Page](./assets/SS/homePage.png)
*Figure 1 — Home / Landing page with Log In and Create an Account buttons*

![Register Page](./assets/SS/registerUser.png)
*Figure 2 — Sign Up (Register) form with username, email, and password fields*

![Login Page](./assets/SS/login.png)
*Figure 3 — Login page with email and password fields*

![OTP Verification](./assets/SS/otpVerification.png)
*Figure 4 — OTP verification page (6-digit code, 5-minute expiry)*

### Event Browsing

![Events Listing](./assets/SS/homePage.png)
*Figure 5 — Events listing with search and category / date filters*

![Shows Listing](./assets/SS/viewShows.png)
*Figure 6 — Available shows with time, screen, price, and seat count*

### Seat Selection

![Seat Grid](./assets/SS/showSeat.png)
*Figure 7 — Colour-coded seat grid showing all available seats. Tiers: Royal (gold) / Elite (blue) / Standard (green)*

![Seat Locked](./assets/SS/seatLocked.png)
*Figure 8 — Seat A6 locked by current user (orange). Bottom panel shows locked seat, total price, and Proceed to Pay button. Locks expire in 15 minutes.*

### Payment

![Razorpay Modal](./assets/SS/payment.png)
*Figure 9 — Razorpay checkout modal showing UPI, Cards, Netbanking, Wallet, and Pay Later options*

![Payment Successful](./assets/SS/paymentSuccessful.png)
*Figure 10 — Payment Successful screen (Razorpay) — auto-redirects after 4 seconds*

![Booking Confirmation](./assets/SS/bookingConfirmed.png)
*Figure 11 — Booking Confirmed page — tickets reserved successfully*

### Booking Management

![Booking History](./assets/SS/myBookings.png)
*Figure 12 — User booking history (My Bookings) with countdown timers, status badges, and Cancel buttons. Cancellation is only allowed more than 72 hours before show time.*

### Admin Panel

![Admin Dashboard](./assets/SS/adminDashboard.png)
*Figure 13 — Admin Dashboard showing all events and shows with action controls*

![Admin Create Event](./assets/SS/adminCreatesEvent.png)
*Figure 14 — Admin: Create Event form with name, category, venue, date, and description*

![Admin Manage Seats](./assets/SS/adminManageSeats.png)
*Figure 15 — Admin: Manage Seats — generate grid, regenerate, and view all seat statuses*

![Admin Create Show](./assets/SS/adminCreatesShow.png)
*Figure 16 — Admin: Create Show form with event, show time, screen, seats, and price*

![Admin All Bookings](./assets/SS/adminBookings.png)
*Figure 17 — Admin: All Bookings view across all users with filter by event, seat, date, and status*

![Admin Reserve Seat](./assets/SS/adminBookingSeats.png)
*Figure 18 — Admin: Reserve Seat dialog — mark any seat as BOOKED directly without payment*

### Email Notifications

![OTP Email](./assets/SS/loginOTP.png)
*Figure 19 — OTP email: 'Your Ticket Booking OTP' with 6-digit code and 5-minute expiry notice*

![Booking Confirmation Email](./assets/SS/ticketConfirmation.png)
*Figure 20 — Booking confirmation email with PDF ticket (TicketHub-TKT-XXXXXXXX.pdf) attached as an attachment*

![Cancellation Email](./assets/SS/ticketCancellation.png)
*Figure 21 — Cancellation email: 'TicketHub — Booking Cancelled' with booking ref, seat, and show time*

---

## 5. System Diagrams

### Architecture Diagram

![Architecture](./assets/diagrams/TicketHubArchitectureDiagram.drawio.svg)
*Figure 22 — System architecture showing all layers, controllers, services, repositories, and external integrations*

### Entity-Relationship Diagram

![ER Diagram](./assets/diagrams/TickethubEntityDiagram.drawio.svg)
*Figure 23 — Database ER diagram covering all 7 tables with relationships*

### Use Case Diagram

![Use Case](./assets/diagrams/TicketHubUseCaseDiagram.drawio.svg)
*Figure 24 — Use case diagram for Guest, Registered User, and Admin actors*

### Activity Diagram

![Activity](./assets/diagrams/TicketHubActivityDiagram.drawio.svg)
*Figure 25 — Complete user booking workflow from login to cancellation*

### Sequence Diagram

![Sequence](./assets/diagrams/TicketHubSequenceDiagram.drawio.svg)
*Figure 26 — Interaction sequence across all system components (6 phases)*

---

## 6. Project Structure

```text
src/main/java/com/ticketbooking/
├── TicketBookingApplication.java
├── config/
│   └── AdminSeeder.java              → Seeds admin user on startup
├── controller/
│   ├── AuthController.java           → Login, signup, OTP verification
│   ├── HomeController.java           → Landing page
│   ├── EventController.java          → Event and show browsing
│   ├── SeatController.java           → Seat grid, lock/unlock
│   ├── BookingController.java        → Booking history, cancellation
│   ├── PaymentController.java        → REST: Razorpay order + verify
│   └── AdminController.java          → All admin operations
├── service/
│   ├── UserService.java
│   ├── OtpService.java
│   ├── EventService.java
│   ├── ShowService.java
│   ├── SeatService.java
│   ├── BookingService.java
│   └── PdfTicketService.java
├── repository/
│   ├── UserRepository.java
│   ├── OtpVerificationRepository.java
│   ├── EventRepository.java
│   ├── ShowRepository.java
│   ├── SeatRepository.java           → @Lock(PESSIMISTIC_WRITE)
│   ├── BookingRepository.java
│   └── PaymentRepository.java
├── entity/
│   ├── User.java
│   ├── OtpVerification.java
│   ├── Event.java
│   ├── Show.java
│   ├── Seat.java
│   ├── Booking.java
│   └── Payment.java
├── dto/
│   ├── UserSignupDto.java
│   ├── OtpVerifyDto.java
│   ├── EventDto.java
│   ├── ShowDto.java
│   ├── SeatDto.java
│   └── BookingConfirmDto.java
├── scheduler/
│   └── SeatLockExpiryScheduler.java  → @Scheduled every 60 seconds
├── security/
│   ├── SecurityConfig.java           → BCrypt, CSRF, session config
│   ├── OtpCheckFilter.java           → Blocks unverified users
│   ├── CustomUserDetailsService.java → Loads user by email
│   ├── LoginSuccessHandler.java      → Auto-sends OTP on login
│   └── CustomLogoutHandler.java      → Releases locks on logout
└── exception/
    ├── GlobalExceptionHandler.java   → @ControllerAdvice
    ├── SeatNotAvailableException.java
    ├── OtpExpiredException.java
    ├── DuplicateBookingException.java
    └── ResourceNotFoundException.java

src/main/resources/
├── application.properties
├── static/
│   ├── css/
│   │   └── style.css
│   └── js/
│       ├── payment.js                → Razorpay checkout integration
│       └── logout-confirm.js         → Logout overlay
└── templates/                        → 19 Thymeleaf HTML pages

assets/
├── SS/                               → UI screenshots (PNG)
├── diagrams/                         → System diagrams (SVG)
└── docs/                             → Offline project documentation
    ├── schema.sql                    → Full database schema
    ├── API.md                        → Endpoint documentation
    └── TicketHub_Documentation.pdf   → Complete project documentation (PDF)
```
---

## 7. Setup & Installation

### Prerequisites

- Java 17 or higher
- Maven 3.8+ (or use the included `./mvnw` wrapper)
- MariaDB 10.6 or higher
- Gmail account with App Password (for OTP and ticket emails)
- Razorpay account — test mode works fine ([dashboard.razorpay.com](https://dashboard.razorpay.com/app/keys))

### Step 1 — Clone the Repository

```bash
git clone https://github.com/hello-aaditya/ticketHub.git
cd ticketHub
```

### Step 2 — Create the Database

Open MariaDB CLI or any database tool and run:

```sql
CREATE DATABASE IF NOT EXISTS tickethub_db CHARACTER SET utf8mb4;
```

Optionally run the full schema to create tables manually:

```bash
mariadb -u YOUR_USER -p tickethub_db < assets/docs/schema.sql
```

Or let Hibernate handle table creation automatically — `spring.jpa.hibernate.ddl-auto=update` is already set in `application.properties`.

### Step 3 — Set Up the `.env` File

The repository includes a `.env.example` file listing every variable the app needs, with placeholder values. It is safe to commit because it contains no real credentials — it is purely a template.

Copy it to create your actual `.env`:

```bash
cp .env.example .env
```

Then open `.env` and fill in your real values:

```env
DB_USERNAME=your_db_username
DB_PASSWORD=your_db_password
MAIL_USERNAME=your_email@gmail.com
MAIL_PASSWORD=your_gmail_app_password
RAZORPAY_KEY_ID=rzp_test_your_key_id
RAZORPAY_KEY_SECRET=your_razorpay_secret
```

The `spring-dotenv` library loads `.env` automatically at startup — no manual export or system environment variable setup needed.

>  **`.env` is already in `.gitignore`** and will never be committed. Never remove it from `.gitignore` or push it to GitHub. Only `.env.example` belongs in version control.

> **Gmail App Password:** Do not use your regular Gmail password. Generate an App Password at [myaccount.google.com → Security → App Passwords](https://myaccount.google.com/apppasswords).

### Step 4 — Build and Run

```bash
./mvnw clean spring-boot:run
```

Or build the JAR and run it directly:

```bash
./mvnw clean package -DskipTests
java -jar target/ticket-booking-system-1.0.0.jar
```

### Step 5 — Open in Browser

Navigate to **http://localhost:8080**

---

## 8. How to Run After Cloning

Once the initial setup is complete, every subsequent run only needs:

**1. Start MariaDB**

```bash
# Linux
sudo systemctl start mariadb

# macOS (Homebrew)
brew services start mariadb

# Windows
net start MariaDB
```

**2. Run the application**

```bash
./mvnw spring-boot:run
```

**3. Login as Admin**

| Field    | Value               |
|----------|---------------------|
| Email    | admin@tickethub.com |
| Password | admin123            |

The admin account is auto-created on every startup by `AdminSeeder.java`.

**4. Login as User**

Register a new account at `/signup`. An OTP will be sent to the registered email. Verify the OTP to access the platform.

**5. Razorpay Test Mode**

| Field  | Value                    |
|--------|--------------------------|
| Card   | `4111 1111 1111 1111`    |
| CVV    | Any 3 digits             |
| Expiry | Any future date          |
| OTP    | `1234` (test mode)       |

**6. Stop the application**

Press `Ctrl + C` in the terminal.

---

## 9. Docker Deployment

TicketHub ships with a multi-stage `Dockerfile` and a `docker-compose.yml`. There are two ways to run the app with Docker depending on your goal.

---

### How `.env` and `.env.example` work with Docker

| File | Committed to Git | Purpose |
|------|-----------------|---------|
| `.env.example` |  Yes | Template listing every variable name with placeholder values. Safe to share. |
| `.env` |  No (gitignored) | Your real credentials. Created locally by copying `.env.example`. |

Both Docker approaches below read **`.env` at runtime** — never during `docker build`. The `.dockerignore` file explicitly excludes `.env` from the build context so secrets are never baked into the image.

If you have not created `.env` yet:

```bash
cp .env.example .env
# Open .env and fill in your real values
```

---

### Understanding the two approaches

| | Option A — Docker Compose | Option B — Image only |
|---|---|---|
| **What it runs** | App + MariaDB together | Spring Boot app only |
| **Database** | Fresh containerised MariaDB — no local DB needed | Connects to your existing local MariaDB |
| **Best for** | Running full stack locally in isolation | Pushing image to DockerHub / deployment |
| **Port** | `8080` on host → `8080` in container | `8080` on host → `8080` in container |
| **Reads `.env`** | Automatically — Docker Compose loads it and substitutes every `${VAR}` in `docker-compose.yml` | Via `--env-file .env` flag on `docker run` |

---

### Option A — Docker Compose *(Recommended for local full-stack run)*

No local MariaDB installation needed. One command starts everything.

**Step 1 — Start everything**

```bash
docker-compose up --build
```

This single command will:
1. Pull `mariadb:10.11` (first run only — cached after that)
2. Start the `tickethub-db` container
3. Build the Spring Boot image from your `Dockerfile`
4. Start `tickethub-app` and connect it to the database via the internal `db` hostname
5. Read your `.env` file and inject all `${VARIABLE}` values automatically

**Step 2 — Open in browser**

```
http://localhost:8080
```

```bash
# Stop containers, keep database data (stored in mariadb_data volume)
docker-compose down

# Stop AND wipe all data (deletes the mariadb_data volume — fresh DB on next start)
docker-compose down -v
```

**Other useful commands:**

```bash
docker-compose logs -f           # Follow live logs for all containers
docker-compose logs -f app       # App container logs only
docker-compose up --build app    # Rebuild and restart just the app after a code change
```

---

### Option B — Docker Image only *(for DockerHub / deployment)*

Builds a standalone image of the Spring Boot app. MariaDB is **not** included — it is provided separately by whoever deploys via `docker-compose.yml`.

**Step 1 — Build the image**

```bash
docker build -t tickethub:1.0 .
```

The `Dockerfile` uses a **two-stage build**:
- **Stage 1 — builder:** `eclipse-temurin:17-jdk-alpine` — downloads dependencies, compiles, packages the JAR
- **Stage 2 — runtime:** `eclipse-temurin:17-jre-alpine` — copies only the JAR, runs as a non-root user (`ticketuser`) for security

**Step 2 — Verify the image**

```bash
docker images
```

Expected output:

```
REPOSITORY    TAG     IMAGE ID       CREATED          SIZE
tickethub     1.0     <id>           X minutes ago    ~180MB
```

**Step 3 — Run locally (connects to your local MariaDB)**

```bash
docker run -d \
  --name tickethub-app \
  -p 8080:8080 \
  --env-file .env \
  -e SPRING_DATASOURCE_URL=jdbc:mariadb://host.docker.internal:3306/tickethub_db \
  tickethub:1.0
```

- `--env-file .env` — loads all variables from `.env` into the container at runtime (DB credentials, mail config, Razorpay keys). This is the only way secrets enter the container — never via the image itself.
- `-e SPRING_DATASOURCE_URL=...` — overrides the DB URL to point at your host machine's MariaDB instead of a compose container.
- `host.docker.internal` — resolves to your host machine from inside Docker. Works on Docker Desktop (macOS / Windows). On Linux, replace with your machine's local IP (e.g. `192.168.1.x`).

**Step 4 — Check it is running**

```bash
docker ps
docker logs tickethub-app
```

**Step 5 — Stop and remove**

```bash
docker stop tickethub-app && docker rm tickethub-app
```

---

### Pushing to DockerHub

Push **only the Spring Boot image** to DockerHub. Do **not** push MariaDB — users pull the official `mariadb:10.11` image themselves via `docker-compose.yml`.

```bash
# Log in
docker login

# Tag with your DockerHub username
docker tag tickethub:1.0 kumaraaditya/tickethub:1.0

# Push
docker push kumaraaditya/tickethub:1.0
```

Go to [hub.docker.com](https://hub.docker.com) to verify. Anyone can then pull and run your app with:

```bash
docker pull kumaraaditya/tickethub:1.0
```

---

### What goes where — GitHub vs DockerHub

| What | Where | Why |
|------|-------|-----|
| Source code | GitHub | Version control, collaboration |
| `Dockerfile` | GitHub | Others can build the image themselves |
| `docker-compose.yml` | GitHub | Others can spin up the full stack locally |
| `.env.example` | GitHub | Template — shows which variables are needed, no real values |
| `.env` | **Nowhere** — gitignored | Contains real secrets — never commit |
| `tickethub:1.0` image | DockerHub | Deployable artifact — no build step needed |
| `mariadb` image | DockerHub (official) | Users pull it themselves via compose |


---

## 10. Configuration

All configuration lives in `src/main/resources/application.properties`. Secrets are loaded from the `.env` file via `spring-dotenv`.

```properties
# Server
server.port=8080

# Database
spring.datasource.url=jdbc:mariadb://localhost:3306/tickethub_db
spring.datasource.username=${DB_USERNAME}
spring.datasource.password=${DB_PASSWORD}

# Hibernate
spring.jpa.hibernate.ddl-auto=update

# Gmail SMTP
spring.mail.host=smtp.gmail.com
spring.mail.port=587
spring.mail.username=${MAIL_USERNAME}
spring.mail.password=${MAIL_PASSWORD}

# Razorpay
razorpay.key.id=${RAZORPAY_KEY_ID}
razorpay.key.secret=${RAZORPAY_KEY_SECRET}
```

**If email is not configured**, OTP verification can be bypassed manually:

```sql
UPDATE users SET otp_verified = TRUE WHERE email = 'your@email.com';
```

---

## 11. Database Schema

Full schema available at `assets/docs/schema.sql`.

| Table              | Purpose                                        |
|--------------------|------------------------------------------------|
| `users`            | User accounts with roles (USER / ADMIN)        |
| `otp_verification` | OTP codes with expiry and verification state   |
| `event`            | Event details with active/inactive flag        |
| `shows`            | Individual showtimes linked to events          |
| `seat`             | Each seat per show with status and lock info   |
| `booking`          | Confirmed bookings with unique reference       |
| `payment`          | Razorpay transaction records                   |

**Key indexes:**
- `idx_seat_status` — faster seat availability queries
- `idx_seat_locked_at` — faster scheduler expiry checks
- `idx_payment_status` and `idx_payment_user` — payment lookup performance

---

## 12. API Reference

Most endpoints return Thymeleaf-rendered HTML pages. Only the payment endpoints return JSON.

| Method | Endpoint                              | Description                      | Auth  |
|--------|---------------------------------------|----------------------------------|-------|
| POST   | `/payment/create-order`               | Create Razorpay order            | User  |
| POST   | `/payment/verify`                     | Verify HMAC-SHA256 signature     | User  |
| POST   | `/shows/{showId}/seats/{seatId}/lock` | Lock a seat (pessimistic)        | User  |
| POST   | `/shows/{showId}/seats/{seatId}/unlock`| Unlock a seat                   | User  |
| POST   | `/booking/{id}/cancel`                | Cancel booking + auto refund     | User  |
| POST   | `/admin/events/{id}/force-delete`     | Force delete event (cascade)     | Admin |
| POST   | `/admin/shows/{id}/force-delete`      | Force delete show (cascade)      | Admin |
| POST   | `/admin/seats/{seatId}/reserve`       | Reserve seat without payment     | Admin |

Full endpoint documentation with request/response schemas: [assets/docs/API.md](assets/docs/API.md)

---

## 13. Key Design Decisions

| Decision                        | Reason                                                         |
|---------------------------------|----------------------------------------------------------------|
| Pessimistic locking             | Prevents double-booking under concurrent seat selection        |
| OTP on every login              | Enforces two-factor authentication for every session           |
| 72-hour cancellation cutoff     | Prevents last-minute cancellations that leave seats unsold     |
| HMAC-SHA256 payment verification| Blocks forged payment confirmations from reaching the server   |
| Force delete with cascade refund| Maintains data integrity while refunding affected users        |
| Scheduler at 60-second interval | Releases expired locks without user interaction                |
| Admin payment bypass            | Admin bookings are operational — payment would be unnecessary  |
| `.env` for secrets              | Secrets never end up in version control                        |

The locking implementation uses `@Lock(LockModeType.PESSIMISTIC_WRITE)` on the `SeatRepository.findByIdWithLock()` query. This translates to a `SELECT ... FOR UPDATE` SQL statement, which places a row-level lock on the seat record. If two users click the same seat at the exact same time, the database serializes the requests — only the first transaction succeeds, and the second sees a `LOCKED` status upon acquiring the lock.

---

## 14. Testing

All features were tested manually. No automated unit or integration tests are written in this version.

| Scenario                           | Expected Result                    | Status  |
|------------------------------------|------------------------------------|---------|
| Login with wrong password          | "Bad credentials" error shown      |  Pass |
| Login with correct credentials     | OTP auto-sent to email             |  Pass |
| Enter expired OTP                  | Error message + resend option      |  Pass |
| Lock same seat from two accounts   | Second lock attempt rejected       |  Pass |
| Complete Razorpay payment          | Booking confirmed + PDF email sent |  Pass |
| Tamper with payment signature      | Verification fails, seats released |  Pass |
| Cancel booking within 72 hours     | Cancel button not visible          |  Pass |
| Cancel booking beyond 72 hours     | Refund issued via Razorpay         |  Pass |
| Wait 15+ minutes without paying    | Seat auto-released by scheduler    |  Pass |
| Book more than 6 seats             | Warning shown, action blocked      |  Pass |
| Force delete event with bookings   | Cascade refund + cancel triggered  |  Pass |
| Admin reserve seat without payment | Seat marked BOOKED directly        |  Pass |

**Tools used:** Chrome DevTools (Network tab), Razorpay Test Mode, real Gmail inbox for OTP/ticket verification, DBeaver for direct database inspection.

**Concurrency testing:** Two browser sessions (normal + incognito) logged into different accounts were used to click the same seat simultaneously. Only one succeeded — the other received a "seat not available" error, confirming the pessimistic lock works correctly.

---

## 15. Known Limitations & Future Scope

### Current Limitations

- **No WebSocket** — the seat grid requires a manual page refresh to see seat changes from other users in real time.
- **`seat_ids` stored as VARCHAR** in the payment table — not normalised; uses comma-separated seat IDs instead of a join table.
- **Synchronous email sending** — no async queue. Email failures are caught and logged but can slow down the booking confirmation response.
- **No automated tests** — all testing is manual; no JUnit or Mockito test suite exists in this version.
- **Single-instance only** — pessimistic locking works correctly on one JVM. A clustered deployment would require a distributed lock (e.g. Redis Redlock).

### Future Scope

- **WebSocket / SSE seat grid** — push real-time seat status updates to all connected clients without polling.
- **Async email with retry queue** — move email dispatch to a background thread with retry logic to avoid blocking the payment response.
- **OAuth2 / Google login** — add social sign-in as an alternative to email/password + OTP.
- **Seat category pricing tiers** — allow different prices per tier (Royal / Elite / Standard) per show rather than a flat show price.
- **Mobile-responsive ticket wallet** — a dedicated "My Tickets" view with QR codes for venue entry scanning.
- **Admin analytics dashboard** — revenue charts, booking trends, and seat occupancy heatmaps per event.
- **Automated test suite** — JUnit 5 + Mockito unit tests and Spring Boot integration tests for all critical flows.

---

## 16. Documentation

| Document | Location |
|----------|----------|
| Full PDF Documentation | [assets/docs/TicketHub_Documentation.pdf](assets/docs/TicketHub_Documentation.pdf) |
| SQL Schema | [assets/docs/schema.sql](assets/docs/schema.sql) |
| API Documentation | [assets/docs/API.md](assets/docs/API.md) |
| Technical Documentation | [assets/docs/technical_documentation.md](assets/docs/technical_documentation.md) |
| System Diagrams (SVG) | [assets/diagrams/](assets/diagrams/) |
| UI Screenshots | [assets/SS/](assets/SS/) |
