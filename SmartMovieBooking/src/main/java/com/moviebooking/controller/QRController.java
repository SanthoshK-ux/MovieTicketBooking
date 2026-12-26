package com.moviebooking.controller;

import com.moviebooking.model.Booking;
import com.moviebooking.model.BookingStatus;
import com.moviebooking.model.Role;
import com.moviebooking.model.Ticket;
import com.moviebooking.model.TicketStatus;
import com.moviebooking.service.BookingService;
import com.moviebooking.service.MovieService;
import com.moviebooking.service.QRService;
import org.springframework.security.core.Authentication;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import java.util.Map;
import java.util.Objects;

/**
 * QR code endpoints: movie QR images (deep links), ticket QR images and the
 * backend validation endpoint used by the admin ticket scanner page.
 */
@Controller
public class QRController {

    private final QRService qrService;
    private final BookingService bookingService;
    private final MovieService movieService;

    public QRController(QRService qrService, BookingService bookingService, MovieService movieService) {
        this.qrService = qrService;
        this.bookingService = bookingService;
        this.movieService = movieService;
    }

    @GetMapping(value = "/qr/movie/{movieId}", produces = MediaType.IMAGE_PNG_VALUE)
    @ResponseBody
    public ResponseEntity<byte[]> movieQr(@PathVariable @NonNull Long movieId) {
        return ResponseEntity.ok()
                .contentType(Objects.requireNonNull(MediaType.IMAGE_PNG))
                .body(qrService.movieQrPng(movieService.findById(movieId)));
    }

    @GetMapping(value = "/qr/ticket/{bookingId}", produces = MediaType.IMAGE_PNG_VALUE)
    @ResponseBody
    public ResponseEntity<byte[]> ticketQr(@PathVariable @NonNull Long bookingId,
                                           Authentication authentication) {
        Booking booking = bookingService.getBooking(bookingId);
        boolean owner = Objects.equals(booking.getUser().getEmail(), authentication.getName());
        boolean admin = authentication.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_" + Role.ADMIN.name()));
        if (!owner && !admin) {
            throw new IllegalStateException("You can only view your own ticket.");
        }
        Ticket ticket = bookingService.ticketFor(bookingId);
        if (booking.getStatus() != BookingStatus.CONFIRMED
                || ticket == null || ticket.getStatus() != TicketStatus.ACTIVE) {
            throw new IllegalStateException("This booking does not have an active ticket.");
        }
        return ResponseEntity.ok()
                .contentType(Objects.requireNonNull(MediaType.IMAGE_PNG))
                .body(qrService.ticketQrPng(booking, ticket.getToken()));
    }

    /** Called by the ticket scanner page (camera decode or manual token entry). */
    @PostMapping("/qr/validate")
    @ResponseBody
    public Map<String, Object> validate(@RequestParam String token) {
        return bookingService.validateTicket(token);
    }
}
