package com.moviebooking.repository;

import com.moviebooking.model.Feedback;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface FeedbackRepository extends JpaRepository<Feedback, Long> {

    List<Feedback> findTop5ByOrderByCreatedAtDesc();

    List<Feedback> findAllByOrderByCreatedAtDesc();

    List<Feedback> findByMovieId(Long movieId);
}
