package com.moviebooking.repository;

import com.moviebooking.model.Show;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface ShowRepository extends JpaRepository<Show, Long> {

    List<Show> findByMovieIdOrderByShowDateAscShowTimeAsc(Long movieId);

    List<Show> findByShowDateGreaterThanEqualOrderByShowDateAscShowTimeAsc(LocalDate date);

    boolean existsByScreenIdAndShowDateAndShowTime(Long screenId, LocalDate date, java.time.LocalTime time);
}
