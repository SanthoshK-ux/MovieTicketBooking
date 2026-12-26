package com.moviebooking.repository;

import com.moviebooking.model.Movie;
import com.moviebooking.model.MovieStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface MovieRepository extends JpaRepository<Movie, Long> {

    List<Movie> findByStatusOrderByReleaseDateDesc(MovieStatus status);

    List<Movie> findByTitleContainingIgnoreCaseOrGenreContainingIgnoreCase(String title, String genre);
}
