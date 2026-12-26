package com.moviebooking.repository;

import com.moviebooking.model.Seat;
import jakarta.transaction.Transactional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface SeatRepository extends JpaRepository<Seat, Long> {

    List<Seat> findByShowIdOrderBySeatRowAscSeatColAsc(Long showId);

    List<Seat> findByIdInAndShowId(List<Long> ids, Long showId);

    long countByShowId(Long showId);

    @Transactional
    @Modifying
    void deleteByShowId(Long showId);

    @Query("select s.id from Seat s where s.show.id = :showId")
    List<Long> findSeatIdsByShowId(@Param("showId") Long showId);

    @Query("select s.show.id, count(s) from Seat s where s.show.movie.id = :movieId group by s.show.id")
    List<Object[]> countSeatsPerShowForMovie(@Param("movieId") Long movieId);
}
