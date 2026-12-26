-- =====================================================================
-- SmartMovieBooking reference schema for the existing `movies` database.
-- Hibernate (ddl-auto=update) creates/updates these tables automatically.
-- This file documents the expected relational structure.
-- =====================================================================

CREATE TABLE IF NOT EXISTS users (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    name       VARCHAR(120)  NOT NULL,
    email      VARCHAR(160)  NOT NULL UNIQUE,
    password   VARCHAR(255)  NOT NULL,
    role       VARCHAR(20)   NOT NULL,
    created_at DATETIME(6)   NOT NULL,
    INDEX idx_users_role (role)
);

CREATE TABLE IF NOT EXISTS movies (
    id               BIGINT AUTO_INCREMENT PRIMARY KEY,
    title            VARCHAR(200)  NOT NULL,
    description      TEXT,
    genre            VARCHAR(80),
    language         VARCHAR(60),
    duration_minutes INT,
    release_date     DATE,
    status           VARCHAR(20)   NOT NULL,
    poster_url       VARCHAR(400),
    created_at       DATETIME(6)   NOT NULL,
    INDEX idx_movies_status (status),
    INDEX idx_movies_title (title)
);

CREATE TABLE IF NOT EXISTS theatres (
    id      BIGINT AUTO_INCREMENT PRIMARY KEY,
    name    VARCHAR(160) NOT NULL,
    city    VARCHAR(120),
    address VARCHAR(255)
);

CREATE TABLE IF NOT EXISTS screens (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    theatre_id  BIGINT NOT NULL,
    name        VARCHAR(80) NOT NULL,
    total_rows  INT NOT NULL,
    total_cols  INT NOT NULL,
    CONSTRAINT fk_screens_theatre FOREIGN KEY (theatre_id) REFERENCES theatres (id)
);

CREATE TABLE IF NOT EXISTS shows (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    movie_id   BIGINT NOT NULL,
    screen_id  BIGINT NOT NULL,
    show_date  DATE  NOT NULL,
    show_time  TIME  NOT NULL,
    price      DECIMAL(10,2) NOT NULL,
    CONSTRAINT fk_shows_movie  FOREIGN KEY (movie_id)  REFERENCES movies (id)    ON DELETE CASCADE,
    CONSTRAINT fk_shows_screen FOREIGN KEY (screen_id) REFERENCES screens (id),
    UNIQUE KEY uq_shows_screen_datetime (screen_id, show_date, show_time),
    INDEX idx_shows_movie_date (movie_id, show_date)
);

CREATE TABLE IF NOT EXISTS seats (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    show_id     BIGINT NOT NULL,
    seat_number VARCHAR(10) NOT NULL,
    seat_row    INT NOT NULL,
    seat_col    INT NOT NULL,
    CONSTRAINT fk_seats_show FOREIGN KEY (show_id) REFERENCES shows (id) ON DELETE CASCADE,
    UNIQUE KEY uq_seats_show_number (show_id, seat_number)
);

CREATE TABLE IF NOT EXISTS bookings (
    id           BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id      BIGINT NOT NULL,
    show_id      BIGINT NOT NULL,
    total_amount DECIMAL(10,2) NOT NULL,
    status       VARCHAR(20) NOT NULL,
    booking_time DATETIME(6) NOT NULL,
    CONSTRAINT fk_bookings_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_bookings_show FOREIGN KEY (show_id) REFERENCES shows (id) ON DELETE CASCADE,
    INDEX idx_bookings_user (user_id),
    INDEX idx_bookings_show_status (show_id, status)
);

-- join table; the unique key on seat_id makes double booking impossible at the DB level
CREATE TABLE IF NOT EXISTS booking_seats (
    booking_id BIGINT NOT NULL,
    seat_id    BIGINT NOT NULL,
    PRIMARY KEY (booking_id, seat_id),
    CONSTRAINT fk_bs_booking FOREIGN KEY (booking_id) REFERENCES bookings (id) ON DELETE CASCADE,
    CONSTRAINT fk_bs_seat     FOREIGN KEY (seat_id)     REFERENCES seats (id)    ON DELETE CASCADE,
    UNIQUE KEY uq_bs_seat (seat_id)
);

CREATE TABLE IF NOT EXISTS payments (
    id           BIGINT AUTO_INCREMENT PRIMARY KEY,
    booking_id   BIGINT NOT NULL UNIQUE,
    amount       DECIMAL(10,2) NOT NULL,
    method       VARCHAR(60)   NOT NULL,
    gateway_order_id   VARCHAR(64)  NULL UNIQUE,
    gateway_payment_id VARCHAR(64)  NULL UNIQUE,
    gateway_signature  VARCHAR(128) NULL,
    refund_id           VARCHAR(64)  NULL,
    refund_attempt      INT NOT NULL DEFAULT 0,
    status       VARCHAR(20)   NOT NULL,
    payment_time DATETIME(6)   NOT NULL,
    CONSTRAINT fk_payments_booking FOREIGN KEY (booking_id) REFERENCES bookings (id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS tickets (
    id           BIGINT AUTO_INCREMENT PRIMARY KEY,
    booking_id   BIGINT NOT NULL UNIQUE,
    token        VARCHAR(64) NOT NULL UNIQUE,
    scan_count   INT NOT NULL DEFAULT 0,
    status       VARCHAR(20) NOT NULL,
    last_scan_at DATETIME(6) NULL,
    CONSTRAINT fk_tickets_booking FOREIGN KEY (booking_id) REFERENCES bookings (id) ON DELETE CASCADE
);

-- scan history view (tickets with scan_count > 0); kept inside tickets table
-- plus ticket_scans audit table
CREATE TABLE IF NOT EXISTS ticket_scans (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    ticket_id   BIGINT NOT NULL,
    result      VARCHAR(20) NOT NULL,
    scanned_at  DATETIME(6) NOT NULL,
    CONSTRAINT fk_scans_ticket FOREIGN KEY (ticket_id) REFERENCES tickets (id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS food_items (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    name        VARCHAR(120) NOT NULL,
    description VARCHAR(400),
    category    VARCHAR(60),
    price       DECIMAL(10,2) NOT NULL,
    image_url   VARCHAR(400)
);

CREATE TABLE IF NOT EXISTS food_orders (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id     BIGINT NOT NULL,
    total_amount DECIMAL(10,2) NOT NULL,
    status      VARCHAR(20) NOT NULL,
    order_time  DATETIME(6) NOT NULL,
    CONSTRAINT fk_food_orders_user FOREIGN KEY (user_id) REFERENCES users (id),
    INDEX idx_food_orders_user (user_id)
);

CREATE TABLE IF NOT EXISTS food_order_items (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    food_order_id BIGINT NOT NULL,
    food_item_id  BIGINT NOT NULL,
    quantity      INT NOT NULL,
    unit_price    DECIMAL(10,2) NOT NULL,
    CONSTRAINT fk_foi_order FOREIGN KEY (food_order_id) REFERENCES food_orders (id) ON DELETE CASCADE,
    CONSTRAINT fk_foi_item  FOREIGN KEY (food_item_id)  REFERENCES food_items (id)
);

CREATE TABLE IF NOT EXISTS queue_entries (
    id           BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id      BIGINT NOT NULL,
    queue_number INT NOT NULL UNIQUE,
    status       VARCHAR(20) NOT NULL,
    joined_at    DATETIME(6) NOT NULL,
    CONSTRAINT fk_queue_user FOREIGN KEY (user_id) REFERENCES users (id),
    INDEX idx_queue_status (status, joined_at)
);

CREATE TABLE IF NOT EXISTS feedback (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id         BIGINT NOT NULL,
    movie_id        BIGINT NULL,
    movie_rating    INT,
    theatre_rating  INT,
    food_rating     INT,
    comment         TEXT,
    created_at      DATETIME(6) NOT NULL,
    CONSTRAINT fk_feedback_user  FOREIGN KEY (user_id)  REFERENCES users (id),
    CONSTRAINT fk_feedback_movie FOREIGN KEY (movie_id) REFERENCES movies (id) ON DELETE SET NULL,
    INDEX idx_feedback_created (created_at)
);
