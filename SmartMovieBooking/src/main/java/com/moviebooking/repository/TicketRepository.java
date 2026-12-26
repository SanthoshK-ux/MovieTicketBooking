package com.moviebooking.repository;

import com.moviebooking.model.Ticket;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface TicketRepository extends JpaRepository<Ticket, Long> {

    Optional<Ticket> findByToken(String token);

    Optional<Ticket> findByBookingId(Long bookingId);

    List<Ticket> findByScanCountGreaterThanOrderByLastScanAtDesc(int scanCount);

    /**
     * Atomically marks a ticket as used. Returns 1 when this scan was the first one
     * (valid entry), 0 when the ticket had already been scanned.
     */
    @Modifying
    @Query("update Ticket t set t.scanCount = t.scanCount + 1, t.status = com.moviebooking.model.TicketStatus.USED, " +
            "t.lastScanAt = CURRENT_TIMESTAMP where t.token = :token and t.scanCount = 0 " +
            "and t.status = com.moviebooking.model.TicketStatus.ACTIVE")
    int markScanned(@Param("token") String token);
}
