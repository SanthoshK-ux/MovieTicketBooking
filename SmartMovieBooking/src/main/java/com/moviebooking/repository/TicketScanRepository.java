package com.moviebooking.repository;

import com.moviebooking.model.TicketScan;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TicketScanRepository extends JpaRepository<TicketScan, Long> {

    List<TicketScan> findTop10ByOrderByScannedAtDesc();

    List<TicketScan> findByResultOrderByScannedAtDesc(String result);
}
