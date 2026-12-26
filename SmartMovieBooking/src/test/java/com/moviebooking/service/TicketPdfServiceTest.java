package com.moviebooking.service;

import com.moviebooking.model.Booking;
import com.moviebooking.model.Movie;
import com.moviebooking.model.MovieStatus;
import com.moviebooking.model.Role;
import com.moviebooking.model.Screen;
import com.moviebooking.model.Seat;
import com.moviebooking.model.Show;
import com.moviebooking.model.Theatre;
import com.moviebooking.model.Ticket;
import org.junit.jupiter.api.Test;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.nio.charset.StandardCharsets;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class TicketPdfServiceTest {

    @Test
    void createsDownloadablePdfWithTicketQr() throws Exception {
        QRService qrService = mock(QRService.class);
        BufferedImage image = new BufferedImage(8, 8, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream png = new ByteArrayOutputStream();
        ImageIO.write(image, "PNG", png);
        when(qrService.ticketQrPng(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.anyString()))
                .thenReturn(png.toByteArray());

        Movie movie = new Movie("Movie", "Description", "Drama", "Tamil", 120,
                LocalDate.now(), MovieStatus.NOW_SHOWING, null);
        Theatre theatre = new Theatre("Cinema", "Chennai", "Address");
        Screen screen = new Screen(theatre, "Screen 1", 2, 2);
        Show show = new Show(movie, screen, LocalDate.now().plusDays(1), LocalTime.NOON, BigDecimal.valueOf(200));
        Seat seat = new Seat(show, "A1", 0, 1, true);
        Booking booking = new Booking(
                new com.moviebooking.model.User("Customer", "customer@example.com", "password", Role.CUSTOMER),
                show, Set.of(seat), BigDecimal.ZERO);
        booking.setId(123L);
        Ticket ticket = new Ticket(booking, "ticket-token");

        byte[] pdf = new TicketPdfService(qrService).createTicketPdf(booking, ticket);

        assertTrue(new String(pdf, 0, 5, StandardCharsets.US_ASCII).startsWith("%PDF-"));
        try (var document = Loader.loadPDF(pdf)) {
            assertTrue(new PDFTextStripper().getText(document).contains("NO CHARGE"));
        }
    }
}
