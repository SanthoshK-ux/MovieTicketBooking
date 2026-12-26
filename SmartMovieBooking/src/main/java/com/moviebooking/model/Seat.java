package com.moviebooking.model;

import jakarta.persistence.*;

/**
 * A physical seat created for a specific show. Seats live inside the show so the
 * join table {@code booking_seats} can carry a unique constraint on seat_id,
 * which makes double booking impossible at the database level.
 */
@Entity
@Table(name = "seats",
        uniqueConstraints = @UniqueConstraint(name = "uq_seats_show_number",
                columnNames = {"show_id", "seat_number"}))
public class Seat {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "show_id", nullable = false)
    private Show show;

    @Column(name = "seat_number", nullable = false, length = 10)
    private String seatNumber;

    @Column(name = "seat_row", nullable = false)
    private int seatRow;

    @Column(name = "seat_col", nullable = false)
    private int seatCol;

    /** Rows A and B are premium and cost 1.5x the base show price. */
    @Column(name = "premium", nullable = false)
    private boolean premium;

    public Seat() {
    }

    public Seat(Show show, String seatNumber, int seatRow, int seatCol, boolean premium) {
        this.show = show;
        this.seatNumber = seatNumber;
        this.seatRow = seatRow;
        this.seatCol = seatCol;
        this.premium = premium;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Show getShow() { return show; }
    public void setShow(Show show) { this.show = show; }

    public String getSeatNumber() { return seatNumber; }
    public void setSeatNumber(String seatNumber) { this.seatNumber = seatNumber; }

    public int getSeatRow() { return seatRow; }
    public void setSeatRow(int seatRow) { this.seatRow = seatRow; }

    public int getSeatCol() { return seatCol; }
    public void setSeatCol(int seatCol) { this.seatCol = seatCol; }

    public boolean isPremium() { return premium; }
    public void setPremium(boolean premium) { this.premium = premium; }
}
