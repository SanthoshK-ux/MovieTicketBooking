package com.moviebooking;

import com.moviebooking.model.*;
import com.moviebooking.repository.*;
import com.moviebooking.service.BookingService;
import com.moviebooking.service.RazorpayGatewayService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;

class BookingServiceTest {

    private ShowRepository showRepository;
    private SeatRepository seatRepository;
    private BookingRepository bookingRepository;
    private TicketRepository ticketRepository;
    private PaymentRepository paymentRepository;
    private RazorpayGatewayService razorpayGateway;
    private BookingService bookingService;

    private Show show;
    private Seat regularSeat;
    private Seat premiumSeat;
    private User user;

    @BeforeEach
    void setUp() {
        showRepository = mock(ShowRepository.class);
        seatRepository = mock(SeatRepository.class);
        bookingRepository = mock(BookingRepository.class);
        ticketRepository = mock(TicketRepository.class);
        paymentRepository = mock(PaymentRepository.class);
        TicketScanRepository ticketScanRepository = mock(TicketScanRepository.class);
        razorpayGateway = mock(RazorpayGatewayService.class);
        bookingService = new BookingService(showRepository, seatRepository, bookingRepository,
                paymentRepository, ticketRepository, ticketScanRepository, razorpayGateway);

        Theatre theatre = new Theatre("PVR", "Chennai", "Mall");
        Screen screen = new Screen(theatre, "Screen 1", 10, 12);
        Movie movie = new Movie("Galaxy Odyssey", "desc", "Sci-Fi", "English", 140,
                LocalDate.now(), MovieStatus.NOW_SHOWING, "/images/movies/default.svg");
        show = new Show(movie, screen, LocalDate.now(), LocalTime.of(18, 0), BigDecimal.valueOf(200));

        regularSeat = new Seat(show, "C5", 2, 5, false);
        premiumSeat = new Seat(show, "A1", 0, 1, true);
        user = new User("Sample Customer", "customer@smartmovie.com", "hashed", Role.CUSTOMER);

        when(showRepository.findById(1L)).thenReturn(Optional.of(show));
    }

    @Test
    @SuppressWarnings("null")
    void createBookingConfirmsFreeBookingAndIssuesTicket() {
        when(seatRepository.findByIdInAndShowId(List.of(10L, 11L), 1L))
                .thenReturn(List.of(regularSeat, premiumSeat));
        regularSeat.setId(10L);
        premiumSeat.setId(11L);
        when(bookingRepository.findActiveBookingsHoldingSeats(anyList(), anyList()))
                .thenReturn(List.of());
        when(bookingRepository.save(any(Booking.class))).thenAnswer(invocation -> {
            Booking saved = invocation.getArgument(0);
            saved.setId(99L);
            return saved;
        });
        when(ticketRepository.findByBookingId(99L)).thenReturn(Optional.empty());

        Booking result = bookingService.createBooking(user, 1L, List.of(10L, 11L));

        assertEquals(99L, result.getId());
        assertEquals(BookingStatus.CONFIRMED, result.getStatus());
        assertEquals(0, BigDecimal.ZERO.compareTo(result.getTotalAmount()));
        verify(ticketRepository).save(any(Ticket.class));
        verify(paymentRepository, never()).save(any(Payment.class));
    }

    @Test
    @SuppressWarnings("null")
    void createBookingRejectsSeatAlreadyHeldByAnotherBooking() {
        regularSeat.setId(10L);
        when(seatRepository.findByIdInAndShowId(List.of(10L), 1L)).thenReturn(List.of(regularSeat));
        Booking other = new Booking(user, show, Set.of(regularSeat), BigDecimal.TEN);
        when(bookingRepository.findActiveBookingsHoldingSeats(anyList(), anyList()))
                .thenReturn(List.of(other));

        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> bookingService.createBooking(user, 1L, List.of(10L)));
        assertTrue(ex.getMessage().contains("just booked"));
        verify(bookingRepository, never()).save(any());
    }

    @Test
    void createBookingRequiresAtLeastOneSeat() {
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> bookingService.createBooking(java.util.Objects.requireNonNull(user), 1L, List.of()));
        assertTrue(ex.getMessage().contains("at least one seat"));
    }

    @Test
    void cancelPendingBookingReleasesSeatsAndMarksCancelled() {
        user.setId(5L);
        regularSeat.setId(10L);
        Booking booking = new Booking(user, show, new java.util.LinkedHashSet<>(Set.of(regularSeat)),
                BigDecimal.valueOf(200));
        booking.setId(44L);
        when(bookingRepository.findById(44L)).thenReturn(Optional.of(booking));

        bookingService.cancelPendingBooking(44L, java.util.Objects.requireNonNull(user));

        assertEquals(BookingStatus.CANCELLED, booking.getStatus());
        assertTrue(booking.getSeats().isEmpty());
        verify(bookingRepository).save(booking);
    }

    @Test
    @SuppressWarnings("null")
    void cancelConfirmedBookingIsRejected() {
        user.setId(5L);
        Booking booking = new Booking(user, show, Set.of(regularSeat), BigDecimal.valueOf(200));
        booking.setId(45L);
        booking.setStatus(BookingStatus.CONFIRMED);
        when(bookingRepository.findById(45L)).thenReturn(Optional.of(booking));

        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> bookingService.cancelPendingBooking(45L, user));
        assertTrue(ex.getMessage().contains("Confirmed"));
        verify(bookingRepository, never()).save(any());
    }

    @Test
    @SuppressWarnings("null")
    void confirmsLegacyPendingBookingForFreeWhenItHasNoPaymentRecord() {
        user.setId(5L);
        Booking booking = new Booking(user, show, Set.of(regularSeat), BigDecimal.valueOf(200));
        booking.setId(52L);
        when(bookingRepository.findById(52L)).thenReturn(Optional.of(booking));
        when(paymentRepository.findByBookingId(52L)).thenReturn(Optional.empty());
        when(bookingRepository.save(booking)).thenReturn(booking);
        when(ticketRepository.findByBookingId(52L)).thenReturn(Optional.empty());

        Booking confirmed = bookingService.confirmFreeBooking(52L, user);

        assertEquals(BookingStatus.CONFIRMED, confirmed.getStatus());
        assertEquals(0, BigDecimal.ZERO.compareTo(confirmed.getTotalAmount()));
        verify(ticketRepository).save(any(Ticket.class));
    }

    @Test
    @SuppressWarnings("null")
    void cancellingFreeBookingReleasesSeatsAndInvalidatesTicket() {
        user.setId(5L);
        show.setShowDate(LocalDate.now().plusDays(1));
        Booking booking = new Booking(user, show, Set.of(regularSeat), BigDecimal.ZERO);
        booking.setId(53L);
        booking.setStatus(BookingStatus.CONFIRMED);
        Ticket ticket = new Ticket(booking, "free-ticket-token");
        when(bookingRepository.findById(53L)).thenReturn(Optional.of(booking));
        when(paymentRepository.findByBookingId(53L)).thenReturn(Optional.empty());
        when(ticketRepository.findByBookingId(53L)).thenReturn(Optional.of(ticket));

        BookingService.CancellationResult result = bookingService.requestCancellation(53L, user);

        assertEquals(BookingService.CancellationResult.FREE_CANCELLED, result);
        assertEquals(BookingStatus.CANCELLED, booking.getStatus());
        assertTrue(booking.getSeats().isEmpty());
        assertEquals(TicketStatus.CANCELLED, ticket.getStatus());
        verify(ticketRepository).save(ticket);
    }

    @Test
    @SuppressWarnings("null")
    void confirmsCapturedGatewayPaymentBeforeIssuingTicket() {
        user.setId(5L);
        Booking booking = new Booking(user, show, Set.of(regularSeat), BigDecimal.valueOf(200));
        booking.setId(46L);
        Payment payment = new Payment(booking, BigDecimal.valueOf(200), "Razorpay Checkout");
        payment.setGatewayOrderId("order_46");
        when(bookingRepository.findById(46L)).thenReturn(Optional.of(booking));
        when(paymentRepository.findByBookingId(46L)).thenReturn(Optional.of(payment));
        when(razorpayGateway.verifyPayment("order_46", "pay_46", "valid-signature"))
                .thenReturn(new com.moviebooking.service.RazorpayGatewayService.CapturedPayment(
                        "pay_46", "order_46", 20_000, "INR", "captured", "card"));
        when(ticketRepository.findByBookingId(46L)).thenReturn(Optional.empty());

        Booking confirmed = bookingService.confirmGatewayPayment(
                46L, user, "order_46", "pay_46", "valid-signature");

        assertEquals(BookingStatus.CONFIRMED, confirmed.getStatus());
        assertEquals(PaymentStatus.PAID, payment.getStatus());
        verify(ticketRepository).save(any(Ticket.class));
    }

    @Test
    @SuppressWarnings("null")
    void refundWebhookCancelsBookingAndReleasesSeatsOnlyAfterProcessed() {
        user.setId(5L);
        show.setShowDate(LocalDate.now().plusDays(1));
        Ticket ticket = new Ticket(new Booking(user, show, Set.of(regularSeat), BigDecimal.valueOf(200)), "token");
        Booking booking = ticket.getBooking();
        booking.setId(47L);
        booking.setStatus(BookingStatus.CONFIRMED);
        Payment payment = new Payment(booking, BigDecimal.valueOf(200), "card");
        payment.setGatewayPaymentId("pay_47");
        payment.setRefundId("refund_47");
        payment.setStatus(PaymentStatus.REFUND_PENDING);
        when(paymentRepository.findByGatewayPaymentId("pay_47")).thenReturn(Optional.of(payment));
        when(ticketRepository.findByBookingId(47L)).thenReturn(Optional.of(ticket));

        bookingService.processRefundWebhook("pay_47", "refund_47", "processed");

        assertEquals(PaymentStatus.REFUNDED, payment.getStatus());
        assertEquals(BookingStatus.CANCELLED, booking.getStatus());
        assertTrue(booking.getSeats().isEmpty());
        assertEquals(TicketStatus.CANCELLED, ticket.getStatus());
        verify(ticketRepository).save(ticket);
    }

    @Test
    @SuppressWarnings("null")
    void paidCancellationKeepsSeatsReservedUntilRefundIsProcessed() {
        user.setId(5L);
        show.setShowDate(LocalDate.now().plusDays(1));
        Booking booking = new Booking(user, show, Set.of(regularSeat), BigDecimal.valueOf(200));
        booking.setId(48L);
        booking.setStatus(BookingStatus.CONFIRMED);
        Payment payment = new Payment(booking, BigDecimal.valueOf(200), "card");
        payment.setStatus(PaymentStatus.PAID);
        payment.setGatewayPaymentId("pay_48");
        when(bookingRepository.findById(48L)).thenReturn(Optional.of(booking));
        when(paymentRepository.findByBookingId(48L)).thenReturn(Optional.of(payment));
        when(ticketRepository.findByBookingId(48L)).thenReturn(Optional.empty());
        when(razorpayGateway.refund("pay_48", BigDecimal.valueOf(200), 48L, 1))
                .thenReturn(new RazorpayGatewayService.Refund("refund_48", "pending"));

        BookingService.CancellationResult result = bookingService.requestCancellation(48L, user);

        assertEquals(BookingService.CancellationResult.REFUND_PENDING, result);
        assertEquals(BookingStatus.CONFIRMED, booking.getStatus());
        assertEquals(PaymentStatus.REFUND_PENDING, payment.getStatus());
        assertEquals(1, payment.getRefundAttempt());
        assertFalse(booking.getSeats().isEmpty());
    }

    @Test
    @SuppressWarnings("null")
    void paidCancellationIsRejectedInsideTheTwoHourCutoff() {
        user.setId(5L);
        show.setShowDate(LocalDate.now());
        show.setShowTime(LocalTime.now().plusMinutes(60));
        Booking booking = new Booking(user, show, Set.of(regularSeat), BigDecimal.valueOf(200));
        booking.setId(49L);
        booking.setStatus(BookingStatus.CONFIRMED);
        when(bookingRepository.findById(49L)).thenReturn(Optional.of(booking));

        IllegalStateException exception = assertThrows(IllegalStateException.class,
                () -> bookingService.requestCancellation(49L, user));

        assertTrue(exception.getMessage().contains("2 hours"));
        verifyNoInteractions(razorpayGateway);
    }

    @Test
    @SuppressWarnings("null")
    void capturedPaymentWebhookConfirmsBookingAndIssuesTicket() {
        user.setId(5L);
        Booking booking = new Booking(user, show, Set.of(regularSeat), BigDecimal.valueOf(200));
        booking.setId(50L);
        Payment payment = new Payment(booking, BigDecimal.valueOf(200), "Razorpay Checkout");
        payment.setGatewayOrderId("order_50");
        when(paymentRepository.findByGatewayOrderId("order_50")).thenReturn(Optional.of(payment));
        when(ticketRepository.findByBookingId(50L)).thenReturn(Optional.empty());

        bookingService.processCapturedPaymentWebhook(
                "order_50", "pay_50", 20_000, "INR", "captured", "card");

        assertEquals(BookingStatus.CONFIRMED, booking.getStatus());
        assertEquals(PaymentStatus.PAID, payment.getStatus());
        assertEquals("pay_50", payment.getGatewayPaymentId());
        verify(ticketRepository).save(any(Ticket.class));
    }

    @Test
    @SuppressWarnings("null")
    void capturedPaymentAfterPendingCancellationStartsAutomaticRefund() {
        user.setId(5L);
        Booking booking = new Booking(user, show, Set.of(regularSeat), BigDecimal.valueOf(200));
        booking.setId(51L);
        booking.setStatus(BookingStatus.CANCELLED);
        booking.getSeats().clear();
        Payment payment = new Payment(booking, BigDecimal.valueOf(200), "Razorpay Checkout");
        payment.setGatewayOrderId("order_51");
        payment.setStatus(PaymentStatus.CANCELLED);
        when(paymentRepository.findByGatewayOrderId("order_51")).thenReturn(Optional.of(payment));
        when(razorpayGateway.refund("pay_51", BigDecimal.valueOf(200), 51L, 1))
                .thenReturn(new RazorpayGatewayService.Refund("refund_51", "pending"));

        bookingService.processCapturedPaymentWebhook(
                "order_51", "pay_51", 20_000, "INR", "captured", "card");

        assertEquals(BookingStatus.CANCELLED, booking.getStatus());
        assertEquals(PaymentStatus.REFUND_PENDING, payment.getStatus());
        verify(ticketRepository, never()).save(any(Ticket.class));
        verify(razorpayGateway).refund("pay_51", BigDecimal.valueOf(200), 51L, 1);
    }
}
