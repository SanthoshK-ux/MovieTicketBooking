package com.moviebooking.service;

import com.moviebooking.model.*;
import com.moviebooking.repository.*;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class BookingService {

    private static final List<BookingStatus> ACTIVE_STATUSES =
            List.of(BookingStatus.PENDING, BookingStatus.CONFIRMED);

    private final ShowRepository showRepository;
    private final SeatRepository seatRepository;
    private final BookingRepository bookingRepository;
    private final PaymentRepository paymentRepository;
    private final TicketRepository ticketRepository;
    private final TicketScanRepository ticketScanRepository;
    private final RazorpayGatewayService razorpayGateway;

    public BookingService(ShowRepository showRepository,
                          SeatRepository seatRepository,
                          BookingRepository bookingRepository,
                          PaymentRepository paymentRepository,
                          TicketRepository ticketRepository,
                          TicketScanRepository ticketScanRepository,
                          RazorpayGatewayService razorpayGateway) {
        this.showRepository = showRepository;
        this.seatRepository = seatRepository;
        this.bookingRepository = bookingRepository;
        this.paymentRepository = paymentRepository;
        this.ticketRepository = ticketRepository;
        this.ticketScanRepository = ticketScanRepository;
        this.razorpayGateway = razorpayGateway;
    }

    // ---------------------------------------------------------------- shows

    public Show getShow(@NonNull Long showId) {
        return showRepository.findById(showId)
                .orElseThrow(() -> new IllegalArgumentException("Show not found."));
    }

    public List<Show> showsForMovie(Long movieId) {
        return showRepository.findByMovieIdOrderByShowDateAscShowTimeAsc(movieId);
    }

    public List<Seat> seatsForShow(Long showId) {
        return seatRepository.findByShowIdOrderBySeatRowAscSeatColAsc(showId);
    }

    /** Seat ids already held by a pending or confirmed booking for this show. */
    public Set<Long> bookedSeatIds(Long showId) {
        return bookingRepository.findByShowIdAndStatusIn(showId, ACTIVE_STATUSES).stream()
                .flatMap(b -> b.getSeats().stream())
                .map(seat -> Objects.requireNonNull(seat).getId())
                .collect(Collectors.toSet());
    }

    /** Fast batch seat counts per show for a movie (avoids N+1 queries). */
    public Map<Long, Integer> totalSeatsByShowForMovie(Long movieId) {
        Map<Long, Integer> map = new HashMap<>();
        for (Object[] row : seatRepository.countSeatsPerShowForMovie(movieId)) {
            map.put(((Number) row[0]).longValue(), ((Number) row[1]).intValue());
        }
        return map;
    }

    /** Fast batch booked-seat counts per show for a movie (avoids N+1 queries). */
    public Map<Long, Integer> bookedSeatsByShowForMovie(Long movieId) {
        Map<Long, Integer> map = new HashMap<>();
        for (Object[] row : bookingRepository.countBookedSeatsPerShowForMovie(movieId, ACTIVE_STATUSES)) {
            map.put(((Number) row[0]).longValue(), ((Number) row[1]).intValue());
        }
        return map;
    }

    // -------------------------------------------------------------- bookings

    @Transactional
    public Booking createBooking(@NonNull User user, @NonNull Long showId, List<Long> seatIds) {
        if (seatIds == null || seatIds.isEmpty()) {
            throw new IllegalArgumentException("Please select at least one seat.");
        }
        Show show = getShow(showId);
        List<Long> distinctIds = seatIds.stream().distinct().toList();
        List<Seat> seats = seatRepository.findByIdInAndShowId(distinctIds, showId);
        if (seats.size() != distinctIds.size()) {
            throw new IllegalStateException("Some selected seats no longer exist for this show.");
        }
        List<Booking> conflicting = bookingRepository.findActiveBookingsHoldingSeats(
                seats.stream().map(seat -> Objects.requireNonNull(seat).getId()).toList(), ACTIVE_STATUSES);
        if (!conflicting.isEmpty()) {
            throw new IllegalStateException("One or more selected seats were just booked by someone else. Please pick different seats.");
        }
        Booking booking = new Booking(user, show, new LinkedHashSet<>(seats), BigDecimal.ZERO);
        booking.setStatus(BookingStatus.CONFIRMED);
        Booking saved;
        try {
            saved = bookingRepository.save(booking);
        } catch (DataIntegrityViolationException e) {
            // Unique constraint uq_bs_seat rejected the insert: seat lost a race.
            throw new IllegalStateException("One or more selected seats were just booked by someone else. Please pick different seats.");
        }
        issueTicket(saved);
        return saved;
    }

    @Transactional
    public Booking confirmFreeBooking(@NonNull Long bookingId, @NonNull User user) {
        Booking booking = getBooking(bookingId);
        requireOwner(booking, user);
        if (booking.getStatus() == BookingStatus.CONFIRMED) {
            issueTicket(booking);
            return booking;
        }
        if (booking.getStatus() != BookingStatus.PENDING) {
            throw new IllegalStateException("This booking is no longer available.");
        }
        if (paymentRepository.findByBookingId(bookingId).isPresent()) {
            throw new IllegalStateException(
                    "This older booking has an online payment record. Cancel it and create a new free booking.");
        }

        booking.setTotalAmount(BigDecimal.ZERO);
        booking.setStatus(BookingStatus.CONFIRMED);
        Booking saved = bookingRepository.save(booking);
        issueTicket(saved);
        return saved;
    }

    private void issueTicket(Booking booking) {
        Long bookingId = Objects.requireNonNull(booking.getId());
        if (ticketRepository.findByBookingId(bookingId).isEmpty()) {
            ticketRepository.save(new Ticket(booking, UUID.randomUUID().toString().replace("-", "")));
        }
    }

    public Booking getBooking(@NonNull Long bookingId) {
        return bookingRepository.findById(bookingId)
                .orElseThrow(() -> new IllegalArgumentException("Booking not found."));
    }

    public List<Booking> userBookings(Long userId) {
        return bookingRepository.findByUserIdOrderByBookingTimeDesc(userId);
    }

    @Transactional
    public RazorpayGatewayService.CheckoutOrder createPaymentOrder(@NonNull Long bookingId,
                                                                   @NonNull User user) {
        Booking booking = getBooking(bookingId);
        requireOwner(booking, user);
        if (booking.getStatus() != BookingStatus.PENDING) {
            throw new IllegalStateException("Only pending bookings can be paid.");
        }

        Payment payment = paymentRepository.findByBookingId(bookingId).orElse(null);
        if (payment != null && payment.getStatus() == PaymentStatus.PAID) {
            throw new IllegalStateException("This booking has already been paid.");
        }
        if (payment != null && payment.getGatewayOrderId() != null
                && payment.getStatus() == PaymentStatus.PENDING) {
            return razorpayGateway.checkoutOrder(payment.getGatewayOrderId(), payment.getAmount());
        }

        RazorpayGatewayService.CheckoutOrder order =
                razorpayGateway.createOrder(bookingId, booking.getTotalAmount());
        if (payment == null) {
            payment = new Payment(booking, booking.getTotalAmount(), "Razorpay Checkout");
        }
        payment.setGatewayOrderId(order.orderId());
        payment.setStatus(PaymentStatus.PENDING);
        paymentRepository.save(payment);
        return order;
    }

    @Transactional
    public Booking confirmGatewayPayment(@NonNull Long bookingId, @NonNull User user,
                                         String orderId, String paymentId, String signature) {
        Booking booking = getBooking(bookingId);
        requireOwner(booking, user);
        Payment payment = paymentRepository.findByBookingId(bookingId)
                .orElseThrow(() -> new IllegalStateException("Payment order was not found."));
        if (booking.getStatus() == BookingStatus.CONFIRMED && payment.getStatus() == PaymentStatus.PAID
                && Objects.equals(payment.getGatewayPaymentId(), paymentId)) {
            return booking;
        }
        boolean matchesPendingBooking = booking.getStatus() == BookingStatus.PENDING
                && payment.getStatus() == PaymentStatus.PENDING;
        boolean matchesCancelledBooking = booking.getStatus() == BookingStatus.CANCELLED
                && payment.getStatus() == PaymentStatus.CANCELLED;
        if ((!matchesPendingBooking && !matchesCancelledBooking)
                || !Objects.equals(payment.getGatewayOrderId(), orderId)) {
            throw new IllegalStateException("This payment does not match an active booking.");
        }

        RazorpayGatewayService.CapturedPayment captured =
                razorpayGateway.verifyPayment(orderId, paymentId, signature);
        validateCapturedPayment(booking, captured, orderId, paymentId);
        if (matchesCancelledBooking) {
            initiateLatePaymentRefund(booking, payment, captured);
            return booking;
        }

        confirmCapturedPayment(booking, payment, captured, signature);
        return booking;
    }

    @Transactional
    public void processCapturedPaymentWebhook(String orderId, String paymentId, long amount,
                                             String currency, String status, String method) {
        Payment payment = paymentRepository.findByGatewayOrderId(orderId)
                .orElseThrow(() -> new IllegalArgumentException("Payment order was not found."));
        Booking booking = payment.getBooking();
        if (Objects.equals(payment.getGatewayPaymentId(), paymentId)
                && (payment.getStatus() == PaymentStatus.PAID
                || payment.getStatus() == PaymentStatus.REFUND_PENDING
                || payment.getStatus() == PaymentStatus.REFUNDED
                || payment.getStatus() == PaymentStatus.REFUND_FAILED)) {
            return;
        }
        if (!"captured".equalsIgnoreCase(status)
                || !"INR".equalsIgnoreCase(currency)
                || amount != toMinorUnits(booking.getTotalAmount())) {
            throw new IllegalArgumentException("Captured payment does not match the booking.");
        }

        RazorpayGatewayService.CapturedPayment captured =
                new RazorpayGatewayService.CapturedPayment(paymentId, orderId, amount,
                        currency, status, method == null || method.isBlank() ? "Razorpay Checkout" : method);
        if (booking.getStatus() == BookingStatus.CANCELLED
                && payment.getStatus() == PaymentStatus.CANCELLED) {
            initiateLatePaymentRefund(booking, payment, captured);
        } else if (booking.getStatus() == BookingStatus.PENDING
                && payment.getStatus() == PaymentStatus.PENDING) {
            confirmCapturedPayment(booking, payment, captured, null);
        }
    }

    @Transactional
    public void cancelPendingBooking(@NonNull Long bookingId, @NonNull User user) {
        Booking booking = getBooking(bookingId);
        requireOwner(booking, user);
        if (booking.getStatus() == BookingStatus.CONFIRMED) {
            throw new IllegalStateException("Confirmed bookings cannot be cancelled.");
        }
        if (booking.getStatus() == BookingStatus.PENDING) {
            paymentRepository.findByBookingId(bookingId).ifPresent(payment -> {
                if (payment.getStatus() == PaymentStatus.PENDING) {
                    payment.setStatus(PaymentStatus.CANCELLED);
                    paymentRepository.save(payment);
                }
            });
            booking.getSeats().clear();
            booking.setStatus(BookingStatus.CANCELLED);
            bookingRepository.save(booking);
        }
    }

    @Transactional
    public CancellationResult requestCancellation(@NonNull Long bookingId, @NonNull User user) {
        Booking booking = getBooking(bookingId);
        requireOwner(booking, user);
        if (booking.getStatus() == BookingStatus.PENDING) {
            cancelPendingBooking(bookingId, user);
            return CancellationResult.PENDING_CANCELLED;
        }
        if (booking.getStatus() != BookingStatus.CONFIRMED) {
            throw new IllegalStateException("This booking cannot be cancelled.");
        }

        LocalDateTime showStartsAt = LocalDateTime.of(booking.getShow().getShowDate(),
                booking.getShow().getShowTime());
        if (!LocalDateTime.now().isBefore(showStartsAt.minusHours(2))) {
            throw new IllegalStateException("Bookings can only be cancelled at least 2 hours before the show.");
        }
        Ticket ticket = ticketRepository.findByBookingId(bookingId).orElse(null);
        if (ticket != null && ticket.getStatus() == TicketStatus.USED) {
            throw new IllegalStateException("A scanned ticket cannot be cancelled.");
        }

        Payment payment = paymentRepository.findByBookingId(bookingId).orElse(null);
        if (payment == null) {
            booking.setStatus(BookingStatus.CANCELLED);
            booking.getSeats().clear();
            bookingRepository.save(booking);
            if (ticket != null) {
                ticket.setStatus(TicketStatus.CANCELLED);
                ticketRepository.save(ticket);
            }
            return CancellationResult.FREE_CANCELLED;
        }
        if (payment.getStatus() == PaymentStatus.REFUND_PENDING) {
            return CancellationResult.REFUND_PENDING;
        }
        if (payment.getStatus() != PaymentStatus.PAID
                && payment.getStatus() != PaymentStatus.REFUND_FAILED) {
            throw new IllegalStateException("Only successfully paid bookings can be refunded.");
        }
        if (payment.getGatewayPaymentId() == null) {
            throw new IllegalStateException("This booking has no refundable payment-provider transaction.");
        }

        int attempt = payment.getRefundAttempt() + 1;
        payment.setRefundAttempt(attempt);
        payment.setStatus(PaymentStatus.REFUND_PENDING);
        paymentRepository.save(payment);
        RazorpayGatewayService.Refund refund = razorpayGateway.refund(
                payment.getGatewayPaymentId(), payment.getAmount(), bookingId, attempt);
        payment.setRefundId(refund.refundId());
        if ("processed".equalsIgnoreCase(refund.status())) {
            completeRefund(booking, payment, ticket);
            return CancellationResult.REFUNDED;
        }
        if ("failed".equalsIgnoreCase(refund.status())) {
            payment.setStatus(PaymentStatus.REFUND_FAILED);
            paymentRepository.save(payment);
            return CancellationResult.REFUND_FAILED;
        }
        if (ticket != null) {
            ticket.setStatus(TicketStatus.CANCELLED);
            ticketRepository.save(ticket);
        }
        paymentRepository.save(payment);
        return CancellationResult.REFUND_PENDING;
    }

    public boolean canRequestCancellation(Booking booking, Payment payment) {
        if (booking.getStatus() == BookingStatus.PENDING) {
            return true;
        }
        if (booking.getStatus() != BookingStatus.CONFIRMED) {
            return false;
        }
        LocalDateTime showStartsAt = LocalDateTime.of(booking.getShow().getShowDate(),
                booking.getShow().getShowTime());
        if (!LocalDateTime.now().isBefore(showStartsAt.minusHours(2))) {
            return false;
        }
        return payment == null || payment.getStatus() == PaymentStatus.PAID
                || payment.getStatus() == PaymentStatus.REFUND_FAILED;
    }

    @Transactional
    public void processRefundWebhook(String paymentId, String refundId, String status) {
        Payment payment = paymentRepository.findByGatewayPaymentId(paymentId)
                .orElseThrow(() -> new IllegalArgumentException("Refund payment was not found."));
        if (payment.getStatus() == PaymentStatus.REFUNDED
                || !Objects.equals(payment.getRefundId(), refundId)) {
            return;
        }
        Booking booking = payment.getBooking();
        if ("processed".equalsIgnoreCase(status)) {
            completeRefund(booking, payment, ticketRepository.findByBookingId(booking.getId()).orElse(null));
        } else if ("failed".equalsIgnoreCase(status)) {
            payment.setStatus(PaymentStatus.REFUND_FAILED);
            paymentRepository.save(payment);
            ticketRepository.findByBookingId(payment.getBooking().getId()).ifPresent(ticket -> {
                if (ticket.getStatus() == TicketStatus.CANCELLED) {
                    ticket.setStatus(TicketStatus.ACTIVE);
                    ticketRepository.save(ticket);
                }
            });
        }
    }

    private void validateCapturedPayment(Booking booking, RazorpayGatewayService.CapturedPayment captured,
                                         String orderId, String paymentId) {
        if (!Objects.equals(captured.paymentId(), paymentId)
                || !Objects.equals(captured.orderId(), orderId)
                || !"captured".equalsIgnoreCase(captured.status())
                || !"INR".equalsIgnoreCase(captured.currency())
                || captured.amount() != toMinorUnits(booking.getTotalAmount())) {
            throw new RazorpayGatewayException(
                    "Payment has not been captured for the correct booking amount. Please retry checkout.");
        }
    }

    private void confirmCapturedPayment(Booking booking, Payment payment,
                                        RazorpayGatewayService.CapturedPayment captured,
                                        String signature) {
        payment.setGatewayPaymentId(captured.paymentId());
        payment.setGatewaySignature(signature);
        payment.setMethod(captured.method());
        payment.setStatus(PaymentStatus.PAID);
        paymentRepository.save(payment);
        booking.setStatus(BookingStatus.CONFIRMED);
        bookingRepository.save(booking);
        if (ticketRepository.findByBookingId(booking.getId()).isEmpty()) {
            ticketRepository.save(new Ticket(booking, UUID.randomUUID().toString().replace("-", "")));
        }
    }

    private void initiateLatePaymentRefund(Booking booking, Payment payment,
                                           RazorpayGatewayService.CapturedPayment captured) {
        payment.setGatewayPaymentId(captured.paymentId());
        payment.setMethod(captured.method());
        payment.setStatus(PaymentStatus.PAID);
        paymentRepository.save(payment);

        int attempt = payment.getRefundAttempt() + 1;
        payment.setRefundAttempt(attempt);
        payment.setStatus(PaymentStatus.REFUND_PENDING);
        paymentRepository.save(payment);
        RazorpayGatewayService.Refund refund = razorpayGateway.refund(
                captured.paymentId(), payment.getAmount(), Objects.requireNonNull(booking.getId()), attempt);
        payment.setRefundId(refund.refundId());
        if ("processed".equalsIgnoreCase(refund.status())) {
            payment.setStatus(PaymentStatus.REFUNDED);
        } else if ("failed".equalsIgnoreCase(refund.status())) {
            payment.setStatus(PaymentStatus.REFUND_FAILED);
        }
        paymentRepository.save(payment);
    }

    private void completeRefund(Booking booking, Payment payment, Ticket ticket) {
        payment.setStatus(PaymentStatus.REFUNDED);
        paymentRepository.save(payment);
        booking.setStatus(BookingStatus.CANCELLED);
        booking.getSeats().clear();
        bookingRepository.save(booking);
        if (ticket != null) {
            ticket.setStatus(TicketStatus.CANCELLED);
            ticketRepository.save(ticket);
        }
    }

    private void requireOwner(Booking booking, User user) {
        if (!Objects.equals(booking.getUser().getId(), user.getId())) {
            throw new IllegalStateException("You can only manage your own booking.");
        }
    }

    private long toMinorUnits(BigDecimal amount) {
        try {
            return amount.movePointRight(2).longValueExact();
        } catch (ArithmeticException e) {
            throw new IllegalStateException("Booking amount is invalid.", e);
        }
    }

    public enum CancellationResult {
        PENDING_CANCELLED,
        FREE_CANCELLED,
        REFUND_PENDING,
        REFUNDED,
        REFUND_FAILED
    }

    public Ticket ticketFor(@NonNull Long bookingId) {
        return ticketRepository.findByBookingId(bookingId).orElse(null);
    }

    public Payment paymentFor(@NonNull Long bookingId) {
        return paymentRepository.findByBookingId(bookingId).orElse(null);
    }

    // ------------------------------------------------------ ticket validation

    /**
     * Backend QR validation. The scan transition is a single atomic UPDATE so two
     * concurrent scans can never both succeed for the same ticket.
     */
    @Transactional
    public Map<String, Object> validateTicket(String rawToken) {
        String token = rawToken == null ? "" : rawToken.trim();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("token", token);

        Ticket ticket = ticketRepository.findByToken(token).orElse(null);
        if (token.isEmpty() || ticket == null) {
            audit(ticket, "INVALID");
            result.put("result", "INVALID");
            result.put("message", "Ticket not found in the system.");
            return result;
        }
        if (ticket.getStatus() == TicketStatus.CANCELLED) {
            audit(ticket, "INVALID");
            result.put("result", "INVALID");
            result.put("message", "This ticket was cancelled or refunded.");
            return result;
        }
        Booking booking = ticket.getBooking();
        boolean bookingOk = booking.getStatus() == BookingStatus.CONFIRMED;
        if (!bookingOk) {
            audit(ticket, "INVALID");
            result.put("result", "INVALID");
            result.put("message", "Booking is not confirmed (status: " + booking.getStatus() + ").");
            return result;
        }

        int updated = ticketRepository.markScanned(token);
        if (updated == 1) {
            audit(ticket, "VALID");
            result.put("result", "VALID");
            result.put("message", "Entry granted. Enjoy the show!");
            fillTicketDetails(result, ticket, booking);
            return result;
        }
        audit(ticket, "ALREADY USED");
        result.put("result", "ALREADY USED");
        result.put("message", "This ticket has already been scanned.");
        fillTicketDetails(result, ticket, booking);
        return result;
    }

    private void fillTicketDetails(Map<String, Object> result, Ticket ticket, Booking booking) {
        Show show = booking.getShow();
        Movie movie = show.getMovie();
        Screen screen = show.getScreen();
        result.put("movie", movie.getTitle());
        result.put("customer", booking.getUser().getName());
        result.put("showDate", show.getShowDate().toString());
        result.put("showTime", show.getShowTime().toString());
        result.put("theatre", screen.getTheatre().getName());
        result.put("screen", screen.getName());
        result.put("seats", booking.getSeats().stream()
                .map(seat -> Objects.requireNonNull(seat).getSeatNumber()).sorted().toList());
        result.put("amount", booking.getTotalAmount().toPlainString());
        result.put("scannedAt", LocalDateTime.now().toString());
    }

    private void audit(Ticket ticket, String result) {
        if (ticket != null) {
            ticketScanRepository.save(new TicketScan(ticket, result));
        }
    }

    // ------------------------------------------------------- admin reporting

    public List<Ticket> recentTicketScans() {
        return ticketRepository.findByScanCountGreaterThanOrderByLastScanAtDesc(0);
    }

    public List<Booking> recentBookings() {
        return bookingRepository.findTop8ByOrderByBookingTimeDesc();
    }

    public long totalBookings() {
        return bookingRepository.count();
    }

    /** Bookings per day for the last 7 days, oldest first (dashboard chart). */
    public Map<String, Long> bookingsPerDayLast7Days() {
        LocalDateTime start = LocalDateTime.now().minusDays(6).withHour(0).withMinute(0).withSecond(0).withNano(0);
        List<Booking> bookings = bookingRepository.findByBookingTimeBetween(start, LocalDateTime.now().plusDays(1));
        Map<String, Long> perDay = new TreeMap<>();
        for (int i = 6; i >= 0; i--) {
            perDay.put(java.time.LocalDate.now().minusDays(i).toString(), 0L);
        }
        bookings.forEach(b -> {
            String day = b.getBookingTime().toLocalDate().toString();
            perDay.merge(day, 1L, (total, increment) -> total + increment);
        });
        return perDay;
    }
}
