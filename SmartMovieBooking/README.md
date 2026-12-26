# SmartMovieBooking — Smart Movie Booking and Theatre Management System

A complete Spring Boot 3 + Thymeleaf + MySQL web application for movie ticket booking,
theatre management, food ordering, virtual queues and smart QR ticket validation.

## Technology Stack

- Java 17, Spring Boot 3.2 (Web, Security, Data JPA, Validation, Thymeleaf)
- MySQL (existing `movies` database)
- Bootstrap 5, custom CSS themes, vanilla JavaScript
- ZXing QR code library
- Maven

## Quick Start

1. Make sure MySQL is running locally on port 3306.
2. Configure the password for the `root` MySQL user (empty by default for XAMPP):

   PowerShell
   ```powershell
   $env:DB_PASS="your-mysql-password"
   ```

   The application connects to `jdbc:mysql://localhost:3306/movies` and creates its
   tables inside the existing `movies` database only. No other database is touched.

3. Build and run using the bundled Java and Maven:
   ```powershell
   $env:JAVA_HOME = "$PWD\jdk"
   $env:Path = "$env:JAVA_HOME\bin;$env:Path"
   $env:DB_USER = "root"
   $env:DB_PASS = ""
   .\mvn\bin\mvn.cmd spring-boot:run
   ```

4. Open http://localhost:8080

## Deploy to Render

This project is configured as a Docker web service because Render does not provide
a native Java runtime. Push this project (including `Dockerfile` and `render.yaml`)
to a Git repository, then create a **Blueprint** in Render using that repository.
If the project is inside a larger repository, set the Blueprint/service root directory
to `SmartMovieBooking`.

Before deploying, create an external MySQL database; Render does not provide managed
MySQL. In the Render service environment, set:

| Variable | Value |
|----------|-------|
| `DB_URL` | MySQL JDBC URL, e.g. `jdbc:mysql://<host>:3306/<database>?useSSL=true&serverTimezone=UTC` |
| `DB_USER` | Database username |
| `DB_PASS` | Database password |
| `ADMIN_PASSWORD` | A strong, unique password for the initial `admin@smartmovie.com` account |

The Blueprint prompts for these secrets. Render supplies the listening port automatically.
QR links use Render's public service URL; set `APP_BASE_URL` only when using a custom
domain. The free service uses ephemeral storage, so images uploaded at runtime may be
lost when the service restarts. Use a Render persistent disk on a supported paid plan
or external object storage if uploaded images must be retained.

## Free Ticket Bookings

Selecting seats confirms the booking immediately and issues a QR ticket and downloadable
PDF. No online payment is requested or collected. Free bookings can be cancelled up to
two hours before the show; cancelling releases the seats and invalidates the ticket.

To run the tests locally from PowerShell (from the project directory):

```powershell
$env:JAVA_HOME = "$PWD\jdk"
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
.\mvn\bin\mvn.cmd clean verify
```

## Default Accounts (seeded on first run)

| Role     | Email                      | Password     |
|----------|----------------------------|--------------|
| ADMIN    | admin@smartmovie.com       | admin123     |
| CUSTOMER | customer@smartmovie.com    | customer123  |

New customers can self-register at `/register`.
On Render, the initial admin password must be supplied using `ADMIN_PASSWORD`; the
local default shown above is not used there.

## Modules

- **Authentication** — BCrypt password hashing, role based access (ADMIN/CUSTOMER),
  custom login/register pages, role-aware login redirect.
- **Movie & poster management** — admin uploads JPG/JPEG/PNG/WebP posters (stored in
  `uploads/movies/`, only the URL path is saved in MySQL), with preview, edit and delete;
  missing posters fall back to a bundled default image.
- **Movie QR codes** — each movie gets a QR (`/qr/movie/{id}`) that opens the movie
  details page with poster, shows and seat availability.
- **Booking & seat selection** — interactive seat grid (green available, red booked,
  blue selected), free immediate confirmation, and double-booking prevention via a
  transaction plus the `booking_seats.seat_id` unique constraint.
- **Ticket QR** — confirmed bookings have a unique, owner-protected QR and a
  downloadable PDF.
- **Cancellation** — free bookings can be cancelled until two hours before the show;
  seats are released and the ticket is invalidated.
- **Smart ticket validation** — staff scans with the camera (`/admin/scanner`) or pastes
  the token; the backend validates booking status and marks the ticket used with
  a single atomic UPDATE, returning VALID / INVALID / ALREADY USED plus ticket details.
  Every scan is audited in `ticket_scans`.
- **Food service** — admin CRUD with image uploads; customers browse the menu, use a
  localStorage cart and place orders; admin updates order status.
- **Virtual queue** — customers join the food-counter queue, get a number, live position,
  estimated wait and progress; admin calls next, completes or cancels entries.
- **Feedback** — movie/theatre/food ratings plus comments; admin sees averages and all
  reviews and can remove entries.
- **Themes** — Dark Cinema (default), Light, Purple Neon and Midnight Blue switchable
  from the navbar; selection is stored in `localStorage` and restored on revisit.
- **Admin dashboard** — totals (movies, customers, bookings, shows, food orders, active
  queue), Chart.js booking statistics, scan history, recent bookings and feedback.

## Project Layout

```
SmartMovieBooking/
├── src/main/java/com/moviebooking/
│   ├── MovieBookingApplication.java
│   ├── config/      SecurityConfig, QRConfig, WebConfig, DataSeeder
│   ├── controller/  Auth, Admin, Movie, Booking, QR, Food, Queue, Feedback
│   ├── model/       User, Movie, Theatre, Screen, Show, Seat, Booking, Payment,
│   │                Ticket, TicketScan, FoodItem, FoodOrder, FoodOrderItem,
│   │                QueueEntry, Feedback (+ enums)
│   ├── repository/  Spring Data JPA repositories
│   ├── service/     Auth, Movie, Booking, Razorpay, TicketPdf, QR, Food, Queue, Feedback
│   └── exception/  GlobalExceptionHandler
├── src/main/resources/
│   ├── templates/   auth/, admin/, customer/, fragments/ (+ error.html)
│   ├── static/      css/, js/, images/movies|food|logo (bundled SVG artwork)
│   ├── application.properties
│   └── schema.sql   (reference DDL; Hibernate manages the schema)
├── src/test/java/com/moviebooking/  booking, Razorpay signature and PDF tests
├── uploads/         movies/ and food/ upload targets
├── pom.xml
└── README.md
```

## Notes

- `schema.sql` documents the full relational schema (users, movies, theatres, screens,
  shows, seats, bookings, booking_seats, payments, tickets, ticket_scans, food_items,
  food_orders, food_order_items, queue_entries, feedback) with keys and indexes;
  Hibernate `ddl-auto=update` keeps the live schema in sync.
- Sample movies, shows, per-show seats, food items and the two demo accounts are seeded
  only when the tables are empty, so real data is never overwritten.
- Sample poster and food images are original SVG artwork bundled with the app, so no
  external image links or third-party licensed photos are required.
- Run the tests with `mvn test`.
