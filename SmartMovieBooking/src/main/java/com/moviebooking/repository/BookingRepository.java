package com.moviebooking.repository;

import com.moviebooking.model.Booking;
import com.moviebooking.model.BookingStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface BookingRepository extends JpaRepository<Booking, Long> {

    List<Booking> findByUserIdOrderByBookingTimeDesc(Long userId);

    List<Booking> findByShowIdAndStatusIn(Long showId, List<BookingStatus> statuses);

    boolean existsByShowId(Long showId);

    List<Booking> findTop8ByOrderByBookingTimeDesc();

    List<Booking> findByStatus(BookingStatus status);

    List<Booking> findByBookingTimeBetween(LocalDateTime start, LocalDateTime end);

    @Query("select distinct b from Booking b join b.seats s where s.id in :seatIds and b.status in :statuses")
    List<Booking> findActiveBookingsHoldingSeats(@Param("seatIds") List<Long> seatIds,
                                                @Param("statuses") List<BookingStatus> statuses);

    @Query("select b.show.id, count(s) from Booking b join b.seats s where b.show.movie.id = :movieId and b.status in :statuses group by b.show.id")
    List<Object[]> countBookedSeatsPerShowForMovie(@Param("movieId") Long movieId,
                                                   @Param("statuses") List<BookingStatus> statuses);
}
