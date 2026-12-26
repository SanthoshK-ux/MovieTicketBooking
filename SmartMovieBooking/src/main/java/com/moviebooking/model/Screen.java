package com.moviebooking.model;

import jakarta.persistence.*;

@Entity
@Table(name = "screens")
public class Screen {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "theatre_id", nullable = false)
    private Theatre theatre;

    @Column(nullable = false, length = 80)
    private String name;

    @Column(name = "total_rows", nullable = false)
    private int totalRows = 10;

    @Column(name = "total_cols", nullable = false)
    private int totalCols = 12;

    public Screen() {
    }

    public Screen(Theatre theatre, String name, int totalRows, int totalCols) {
        this.theatre = theatre;
        this.name = name;
        this.totalRows = totalRows;
        this.totalCols = totalCols;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Theatre getTheatre() { return theatre; }
    public void setTheatre(Theatre theatre) { this.theatre = theatre; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public int getTotalRows() { return totalRows; }
    public void setTotalRows(int totalRows) { this.totalRows = totalRows; }

    public int getTotalCols() { return totalCols; }
    public void setTotalCols(int totalCols) { this.totalCols = totalCols; }
}
