package com.moviebooking.controller;

import com.moviebooking.model.*;
import com.moviebooking.service.AuthService;
import com.moviebooking.service.BookingService;
import com.moviebooking.service.MovieService;
import com.moviebooking.service.RazorpayGatewayException;
import com.moviebooking.service.TicketPdfService;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.lang.NonNull;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Seat selection, free booking confirmation and ticket display.
 */
@Controller
public class BookingController {

    private final BookingService bookingService;
    private final MovieService movieService;
    private final AuthService authService;
    private final TicketPdfService ticketPdfService;

    public BookingController(BookingService bookingService, MovieService movieService,
                             AuthService authService, TicketPdfService ticketPdfService) {
        this.bookingService = bookingService;
        this.movieService = movieService;
        this.authService = authService;
        this.ticketPdfService = ticketPdfService;
    }

    @GetMapping("/booking/show/{showId}")
    public String selectSeats(@PathVariable @NonNull Long showId, Model model) {
        Show show = bookingService.getShow(showId);
        List<Seat> seats = bookingService.seatsForShow(showId);
        Set<Long> booked = bookingService.bookedSeatIds(showId);
        List<Show> otherShows = bookingService.showsForMovie(show.getMovie().getId()).stream()
                .filter(s -> s.getShowDate().equals(show.getShowDate())
                        && s.getScreen().getTheatre().getId().equals(show.getScreen().getTheatre().getId()))
                .toList();
        model.addAttribute("show", show);
        model.addAttribute("movie", show.getMovie());
        model.addAttribute("screen", show.getScreen());
        model.addAttribute("theatre", show.getScreen().getTheatre());
        model.addAttribute("poster", movieService.posterOf(show.getMovie()));
        model.addAttribute("seats", seats);
        model.addAttribute("bookedSeatIds", booked);
        model.addAttribute("otherShows", otherShows);
        return "customer/select-seats";
    }

    @PostMapping("/booking/create")
    public String createBooking(Authentication authentication,
                                @RequestParam @NonNull Long showId,
                                @RequestParam(required = false) List<Long> seatIds) {
        User user = authService.findByEmail(java.util.Objects.requireNonNull(authentication.getName()));
        Booking booking = bookingService.createBooking(user, showId, seatIds);
        return "redirect:/ticket/" + booking.getId();
    }

    @GetMapping("/booking/{bookingId}/payment")
    public String removedPaymentPage(@PathVariable @NonNull Long bookingId,
                                     Authentication authentication,
                                     RedirectAttributes redirect) {
        Booking booking = bookingService.getBooking(bookingId);
        User user = authService.findByEmail(java.util.Objects.requireNonNull(authentication.getName()));
        if (!booking.getUser().getId().equals(user.getId())) {
            throw new IllegalStateException("You can only manage your own booking.");
        }
        if (booking.getStatus() == BookingStatus.CONFIRMED) {
            return "redirect:/ticket/" + bookingId;
        }
        redirect.addFlashAttribute("message",
                "Online payment is disabled. Confirm eligible pending bookings for free from My Bookings.");
        return "redirect:/bookings";
    }

    @PostMapping("/booking/{bookingId}/confirm-free")
    public String confirmFreeBooking(@PathVariable @NonNull Long bookingId,
                                     Authentication authentication,
                                     RedirectAttributes redirect) {
        User user = authService.findByEmail(java.util.Objects.requireNonNull(authentication.getName()));
        try {
            bookingService.confirmFreeBooking(bookingId, user);
            return "redirect:/ticket/" + bookingId;
        } catch (IllegalArgumentException | IllegalStateException e) {
            redirect.addFlashAttribute("message", e.getMessage());
            return "redirect:/bookings";
        }
    }

    @GetMapping("/bookings")
    public String myBookings(Authentication authentication, Model model) {
        User user = authService.findByEmail(java.util.Objects.requireNonNull(authentication.getName()));
        List<Booking> bookings = bookingService.userBookings(user.getId());
        Map<Long, List<String>> seatNames = new java.util.LinkedHashMap<>();
        Map<Long, Ticket> tickets = new java.util.LinkedHashMap<>();
        Map<Long, Payment> payments = new java.util.LinkedHashMap<>();
        Map<Long, Boolean> canCancel = new java.util.LinkedHashMap<>();
        for (Booking b : bookings) {
            Long bookingId = Objects.requireNonNull(b.getId());
            seatNames.put(bookingId, b.getSeats().stream()
                    .map(seat -> Objects.requireNonNull(seat).getSeatNumber()).sorted().toList());
            tickets.put(bookingId, bookingService.ticketFor(bookingId));
            Payment payment = bookingService.paymentFor(bookingId);
            payments.put(bookingId, payment);
            canCancel.put(bookingId, bookingService.canRequestCancellation(b, payment));
        }
        model.addAttribute("bookings", bookings);
        model.addAttribute("seatNames", seatNames);
        model.addAttribute("tickets", tickets);
        model.addAttribute("payments", payments);
        model.addAttribute("canCancel", canCancel);
        return "customer/my-bookings";
    }

    @PostMapping("/booking/{bookingId}/cancel")
    public String cancelBooking(@PathVariable @NonNull Long bookingId,
                                Authentication authentication,
                                RedirectAttributes redirect) {
        User user = authService.findByEmail(java.util.Objects.requireNonNull(authentication.getName()));
        try {
            BookingService.CancellationResult result = bookingService.requestCancellation(bookingId, user);
            String message = switch (result) {
                case PENDING_CANCELLED -> "Pending booking cancelled and seats released.";
                case FREE_CANCELLED -> "Free booking cancelled and seats released.";
                case REFUND_PENDING -> "Your refund request is processing. Seats will be released when Razorpay confirms it.";
                case REFUNDED -> "Booking cancelled and refund processed.";
                case REFUND_FAILED -> "Razorpay could not process the refund. Your booking is unchanged; please retry or contact support.";
            };
            redirect.addFlashAttribute("message", message);
        } catch (RazorpayGatewayException | IllegalStateException e) {
            redirect.addFlashAttribute("message", e.getMessage());
        }
        return "redirect:/bookings";
    }

    @GetMapping("/ticket/{bookingId}")
    public String ticket(@PathVariable @NonNull Long bookingId,
                         Authentication authentication, Model model) {
        Booking booking = bookingService.getBooking(bookingId);
        User user = authService.findByEmail(java.util.Objects.requireNonNull(authentication.getName()));
        boolean owner = booking.getUser().getId().equals(user.getId());
        boolean admin = authentication.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_" + Role.ADMIN.name()));
        if (!owner && !admin) {
            throw new IllegalStateException("You can only view your own ticket.");
        }
        if (booking.getStatus() == BookingStatus.PENDING) {
            return "redirect:/booking/" + bookingId + "/payment";
        }
        if (booking.getStatus() != BookingStatus.CONFIRMED) {
            throw new IllegalStateException("This booking no longer has a valid ticket.");
        }
        Ticket ticket = bookingService.ticketFor(bookingId);
        if (ticket == null || ticket.getStatus() != TicketStatus.ACTIVE) {
            throw new IllegalStateException("This booking does not have an active ticket.");
        }
        model.addAttribute("booking", booking);
        model.addAttribute("show", booking.getShow());
        model.addAttribute("movie", booking.getShow().getMovie());
        model.addAttribute("seats", booking.getSeats().stream()
                .map(seat -> Objects.requireNonNull(seat).getSeatNumber()).sorted().toList());
        model.addAttribute("ticket", ticket);
        model.addAttribute("qrUrl", "/qr/ticket/" + bookingId);
        return "customer/ticket";
    }

    @GetMapping("/ticket/{bookingId}/download")
    public ResponseEntity<byte[]> downloadTicket(@PathVariable @NonNull Long bookingId,
                                                 Authentication authentication) {
        Booking booking = bookingService.getBooking(bookingId);
        User user = authService.findByEmail(java.util.Objects.requireNonNull(authentication.getName()));
        boolean owner = Objects.equals(booking.getUser().getId(), user.getId());
        boolean admin = authentication.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_" + Role.ADMIN.name()));
        if (!owner && !admin) {
            throw new IllegalStateException("You can only download your own ticket.");
        }
        if (booking.getStatus() != BookingStatus.CONFIRMED) {
            throw new IllegalStateException("Only confirmed bookings have downloadable tickets.");
        }
        Ticket ticket = bookingService.ticketFor(bookingId);
        if (ticket == null || ticket.getStatus() != TicketStatus.ACTIVE) {
            throw new IllegalStateException("This booking does not have an active ticket.");
        }

        byte[] pdf = ticketPdfService.createTicketPdf(booking, ticket);
        return ResponseEntity.ok()
                .contentType(Objects.requireNonNull(MediaType.APPLICATION_PDF))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename("ticket-" + bookingId + ".pdf", StandardCharsets.UTF_8).build().toString())
                .body(pdf);
    }
}
