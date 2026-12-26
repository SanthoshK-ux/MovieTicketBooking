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
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class QRValidationTest {

    private static final String TOKEN = "ticket-token-123";

    private TicketRepository ticketRepository;
    private BookingService bookingService;
    private Ticket ticket;

    @BeforeEach
    void setUp() {
        ShowRepository showRepository = mock(ShowRepository.class);
        SeatRepository seatRepository = mock(SeatRepository.class);
        BookingRepository bookingRepository = mock(BookingRepository.class);
        ticketRepository = mock(TicketRepository.class);
        PaymentRepository paymentRepository = mock(PaymentRepository.class);
        TicketScanRepository ticketScanRepository = mock(TicketScanRepository.class);
        bookingService = new BookingService(showRepository, seatRepository, bookingRepository,
                paymentRepository, ticketRepository, ticketScanRepository,
                mock(RazorpayGatewayService.class));

        Theatre theatre = new Theatre("PVR", "Chennai", "Mall");
        Screen screen = new Screen(theatre, "Screen 1", 10, 12);
        Movie movie = new Movie("Neon Nights", "desc", "Action", "English", 130,
                LocalDate.now(), MovieStatus.NOW_SHOWING, "/images/movies/default.svg");
        Show show = new Show(movie, screen, LocalDate.now(), LocalTime.of(21, 30), BigDecimal.valueOf(240));

        User user = new User("Sample Customer", "customer@smartmovie.com", "hashed", Role.CUSTOMER);
        Seat seat = new Seat(show, "B7", 1, 7, true);
        Booking booking = new Booking(user, show, Set.of(seat), BigDecimal.valueOf(360));
        booking.setId(7L);
        booking.setStatus(BookingStatus.CONFIRMED);

        ticket = new Ticket(booking, TOKEN);
        ticket.setId(21L);
    }

    @Test
    void unknownTokenIsInvalid() {
        when(ticketRepository.findByToken("missing")).thenReturn(Optional.empty());

        Map<String, Object> result = bookingService.validateTicket("missing");

        assertEquals("INVALID", result.get("result"));
        assertEquals("Ticket not found in the system.", result.get("message"));
    }

    @Test
    void firstScanOfFreeConfirmedTicketIsMarkedValid() {
        when(ticketRepository.findByToken(TOKEN)).thenReturn(Optional.of(ticket));
        when(ticketRepository.markScanned(TOKEN)).thenReturn(1);

        Map<String, Object> result = bookingService.validateTicket(TOKEN);

        assertEquals("VALID", result.get("result"));
        assertEquals("Entry granted. Enjoy the show!", result.get("message"));
        assertEquals("Neon Nights", result.get("movie"));
        assertEquals("Sample Customer", result.get("customer"));
        assertEquals("[B7]", String.valueOf(result.get("seats")));
    }

    @Test
    void secondScanOfSameTokenReportsAlreadyUsed() {
        when(ticketRepository.findByToken(TOKEN)).thenReturn(Optional.of(ticket));
        when(ticketRepository.markScanned(TOKEN)).thenReturn(0);

        Map<String, Object> result = bookingService.validateTicket(TOKEN);

        assertEquals("ALREADY USED", result.get("result"));
        assertEquals("This ticket has already been scanned.", result.get("message"));
    }

    @Test
    void unconfirmedBookingIsRejectedAsInvalid() {
        ticket.getBooking().setStatus(BookingStatus.PENDING);
        when(ticketRepository.findByToken(TOKEN)).thenReturn(Optional.of(ticket));
        when(ticketRepository.markScanned(anyString())).thenThrow(new AssertionError(
                "An unconfirmed ticket must never be marked as used"));

        Map<String, Object> result = bookingService.validateTicket(TOKEN);

        assertEquals("INVALID", result.get("result"));
        assertTrue(String.valueOf(result.get("message")).contains("not confirmed"));
        assertNull(result.get("seats"));
    }

    @Test
    void cancelledTicketCannotBeScanned() {
        ticket.setStatus(TicketStatus.CANCELLED);
        when(ticketRepository.findByToken(TOKEN)).thenReturn(Optional.of(ticket));

        Map<String, Object> result = bookingService.validateTicket(TOKEN);

        assertEquals("INVALID", result.get("result"));
        assertTrue(String.valueOf(result.get("message")).contains("cancelled"));
    }
}
