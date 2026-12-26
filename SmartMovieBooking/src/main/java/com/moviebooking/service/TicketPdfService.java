package com.moviebooking.service;

import com.moviebooking.model.Booking;
import com.moviebooking.model.Ticket;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.pdmodel.graphics.image.LosslessFactory;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.springframework.stereotype.Service;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.format.DateTimeFormatter;
import java.util.Objects;

@Service
public class TicketPdfService {

    private static final PDType1Font REGULAR = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
    private static final PDType1Font BOLD = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);

    private final QRService qrService;

    public TicketPdfService(QRService qrService) {
        this.qrService = qrService;
    }

    public byte[] createTicketPdf(Booking booking, Ticket ticket) {
        try (PDDocument document = new PDDocument();
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            PDPage page = new PDPage(new PDRectangle(420, 600));
            document.addPage(page);

            byte[] qrPng = qrService.ticketQrPng(booking, ticket.getToken());
            BufferedImage qr = ImageIO.read(new ByteArrayInputStream(qrPng));
            if (qr == null) {
                throw new IllegalStateException("Could not create the ticket QR image.");
            }
            PDImageXObject qrImage = LosslessFactory.createFromImage(document, qr);

            try (PDPageContentStream content = new PDPageContentStream(document, page)) {
                text(content, BOLD, 20, 32, 558, "SMART MOVIE BOOKING");
                text(content, REGULAR, 10, 32, 536, "ADMIT ONE  |  PRESENT THIS QR AT THE CINEMA");
                content.moveTo(32, 520);
                content.lineTo(388, 520);
                content.stroke();

                text(content, BOLD, 17, 32, 486, printable(booking.getShow().getMovie().getTitle()));
                text(content, REGULAR, 11, 32, 460,
                        printable(booking.getShow().getScreen().getTheatre().getName()));
                text(content, REGULAR, 10, 32, 442,
                        printable(booking.getShow().getScreen().getName()));

                String showDate = booking.getShow().getShowDate().format(DateTimeFormatter.ISO_LOCAL_DATE);
                String showTime = booking.getShow().getShowTime().format(DateTimeFormatter.ofPattern("HH:mm"));
                text(content, BOLD, 11, 32, 408, "SHOW");
                text(content, REGULAR, 11, 32, 390, showDate + "  |  " + showTime);

                String seats = booking.getSeats().stream()
                        .map(seat -> Objects.requireNonNull(seat).getSeatNumber())
                        .sorted()
                        .reduce((first, next) -> first + ", " + next)
                        .orElse("Unavailable");
                text(content, BOLD, 11, 32, 356, "SEATS");
                text(content, REGULAR, 11, 32, 338, printable(seats));
                String paymentLabel = booking.getTotalAmount().signum() == 0
                        ? "NO CHARGE"
                        : "AMOUNT PAID: INR " + booking.getTotalAmount().toPlainString();
                text(content, REGULAR, 11, 32, 312,
                        "BOOKING ID: " + booking.getId() + "   |   " + paymentLabel);

                content.drawImage(qrImage, 130, 95, 160, 160);
                text(content, REGULAR, 9, 92, 76, "Ticket token: " + ticket.getToken());
                text(content, REGULAR, 9, 32, 40, "This QR is valid for one-time entry only.");
            }

            document.save(output);
            return output.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("Could not generate the downloadable ticket.", e);
        }
    }

    private void text(PDPageContentStream content, PDType1Font font, float size,
                      float x, float y, String value) throws IOException {
        content.beginText();
        content.setFont(font, size);
        content.newLineAtOffset(x, y);
        content.showText(printable(value));
        content.endText();
    }

    private String printable(String value) {
        return value == null ? "" : value.replaceAll("[^\\x20-\\x7E]", "?");
    }
}
