package com.moviebooking.model;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/**
 * Audit row written for every ticket scan attempt; backs the {@code ticket_scans} table
 * used by the admin dashboard scan history.
 */
@Entity
@Table(name = "ticket_scans")
public class TicketScan {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "ticket_id")
    private Ticket ticket;

    @Column(nullable = false, length = 20)
    private String result;

    @Column(name = "scanned_at", nullable = false)
    private LocalDateTime scannedAt = LocalDateTime.now();

    public TicketScan() {
    }

    public TicketScan(Ticket ticket, String result) {
        this.ticket = ticket;
        this.result = result;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Ticket getTicket() { return ticket; }
    public void setTicket(Ticket ticket) { this.ticket = ticket; }

    public String getResult() { return result; }
    public void setResult(String result) { this.result = result; }

    public LocalDateTime getScannedAt() { return scannedAt; }
    public void setScannedAt(LocalDateTime scannedAt) { this.scannedAt = scannedAt; }
}
