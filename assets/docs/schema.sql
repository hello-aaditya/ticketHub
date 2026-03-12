-- =====================================================
-- TicketHub — Full Database Schema
-- Database: MariaDB  |  Schema: tickethub_db
-- Version: 1.0 (Razorpay Payment + Force Delete support)
-- =====================================================

CREATE DATABASE IF NOT EXISTS tickethub_db
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

USE tickethub_db;

-- =====================================================
-- USERS
-- =====================================================
CREATE TABLE IF NOT EXISTS users (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    username        VARCHAR(80)   NOT NULL,
    email           VARCHAR(150)  NOT NULL,
    password        VARCHAR(255)  NOT NULL,
    role            VARCHAR(20)   NOT NULL DEFAULT 'USER',
    otp_verified    BOOLEAN       NOT NULL DEFAULT FALSE,
    enabled         BOOLEAN       NOT NULL DEFAULT TRUE,
    created_at      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uq_users_email    UNIQUE (email),
    CONSTRAINT uq_users_username UNIQUE (username)
) ENGINE=InnoDB;

-- =====================================================
-- OTP VERIFICATION
-- =====================================================
CREATE TABLE IF NOT EXISTS otp_verification (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id     BIGINT        NOT NULL,
    otp_code    VARCHAR(6)    NOT NULL,
    expiry_time DATETIME      NOT NULL,
    verified    BOOLEAN       NOT NULL DEFAULT FALSE,
    created_at  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_otp_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB;

-- =====================================================
-- EVENT
-- =====================================================
CREATE TABLE IF NOT EXISTS event (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    name        VARCHAR(200)  NOT NULL,
    description TEXT,
    venue       VARCHAR(300)  NOT NULL,
    event_date  DATE          NOT NULL,
    category    VARCHAR(100)  NOT NULL,
    created_by  BIGINT        NOT NULL,
    active      BOOLEAN       NOT NULL DEFAULT TRUE,
    created_at  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_event_creator FOREIGN KEY (created_by) REFERENCES users(id) ON DELETE RESTRICT
) ENGINE=InnoDB;

-- =====================================================
-- SHOW
-- =====================================================
CREATE TABLE IF NOT EXISTS `show` (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    event_id        BIGINT        NOT NULL,
    show_time       DATETIME      NOT NULL,
    total_seats     INT           NOT NULL,
    available_seats INT           NOT NULL,
    screen_name     VARCHAR(100)  NOT NULL,
    ticket_price    DOUBLE        NOT NULL DEFAULT 0,
    created_at      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_show_event FOREIGN KEY (event_id) REFERENCES event(id) ON DELETE CASCADE
) ENGINE=InnoDB;

-- =====================================================
-- SEAT
-- =====================================================
CREATE TABLE IF NOT EXISTS seat (
    id                BIGINT AUTO_INCREMENT PRIMARY KEY,
    show_id           BIGINT        NOT NULL,
    seat_number       VARCHAR(10)   NOT NULL,
    status            VARCHAR(20)   NOT NULL DEFAULT 'AVAILABLE',
    seat_type         VARCHAR(20)   NOT NULL DEFAULT 'STANDARD',
    -- ROYAL (front premium), ELITE (middle), STANDARD (back)
    locked_by_user_id BIGINT        NULL,
    locked_at         DATETIME      NULL,

    CONSTRAINT fk_seat_show        FOREIGN KEY (show_id)           REFERENCES `show`(id) ON DELETE CASCADE,
    CONSTRAINT fk_seat_locked_user FOREIGN KEY (locked_by_user_id) REFERENCES users(id)  ON DELETE SET NULL,
    CONSTRAINT uq_seat_show_number UNIQUE (show_id, seat_number)
) ENGINE=InnoDB;

-- Indexes for scheduler and concurrency queries
CREATE INDEX idx_seat_status    ON seat(status);
CREATE INDEX idx_seat_locked_at ON seat(locked_at);

-- =====================================================
-- BOOKING
-- =====================================================
CREATE TABLE IF NOT EXISTS booking (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id     BIGINT        NOT NULL,
    seat_id     BIGINT        NOT NULL,
    show_id     BIGINT        NOT NULL,
    booked_at   DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    status      VARCHAR(20)   NOT NULL DEFAULT 'CONFIRMED',
    booking_ref VARCHAR(20)   NULL,

    CONSTRAINT fk_booking_user FOREIGN KEY (user_id) REFERENCES users(id)    ON DELETE RESTRICT,
    CONSTRAINT fk_booking_seat FOREIGN KEY (seat_id) REFERENCES seat(id)     ON DELETE RESTRICT,
    CONSTRAINT fk_booking_show FOREIGN KEY (show_id) REFERENCES `show`(id)   ON DELETE RESTRICT,
    CONSTRAINT uq_booking_ref  UNIQUE (booking_ref)
) ENGINE=InnoDB;

-- =====================================================
-- PAYMENT  (added in v2.0 — Razorpay integration)
-- =====================================================
CREATE TABLE IF NOT EXISTS payment (
    id                    BIGINT AUTO_INCREMENT PRIMARY KEY,
    razorpay_order_id     VARCHAR(100)  NOT NULL UNIQUE,
    razorpay_payment_id   VARCHAR(100)  NULL,
    razorpay_signature    VARCHAR(300)  NULL,
    amount                DOUBLE        NOT NULL,
    currency              VARCHAR(3)    NOT NULL DEFAULT 'INR',
    status                VARCHAR(20)   NOT NULL DEFAULT 'CREATED',
    -- CREATED → PAID (on verify success) | FAILED (on verify failure)
    user_id               BIGINT        NOT NULL,
    seat_ids              VARCHAR(500)  NOT NULL,
    -- Comma-separated seat IDs covered by this payment
    show_id               BIGINT        NOT NULL,
    created_at            DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_payment_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE RESTRICT
) ENGINE=InnoDB;

CREATE INDEX idx_payment_status  ON payment(status);
CREATE INDEX idx_payment_user    ON payment(user_id);

-- =====================================================
-- SEED: Admin user (password: admin123 — BCrypt hash)
-- Run this once on a fresh database.
-- =====================================================
INSERT INTO users (username, email, password, role, otp_verified, enabled)
VALUES ('admin', 'admin@tickethub.com',
        '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy',
        'ADMIN', TRUE, TRUE)
ON DUPLICATE KEY UPDATE id = id;
