package com.moviebooking.service;

import com.moviebooking.model.Feedback;
import com.moviebooking.model.Movie;
import com.moviebooking.model.User;
import com.moviebooking.repository.FeedbackRepository;
import com.moviebooking.repository.MovieRepository;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Service
public class FeedbackService {

    private final FeedbackRepository feedbackRepository;
    private final MovieRepository movieRepository;

    public FeedbackService(FeedbackRepository feedbackRepository, MovieRepository movieRepository) {
        this.feedbackRepository = feedbackRepository;
        this.movieRepository = movieRepository;
    }

    @Transactional
    public Feedback submit(User user, Long movieId, Integer movieRating, Integer theatreRating,
                           Integer foodRating, String comment) {
        if (movieRating == null && theatreRating == null && foodRating == null
                && (comment == null || comment.isBlank())) {
            throw new IllegalArgumentException("Please provide at least one rating or a comment.");
        }
        Movie movie = movieId == null ? null : movieRepository.findById(movieId).orElse(null);
        Feedback feedback = new Feedback(user, movie,
                clamp(movieRating), clamp(theatreRating), clamp(foodRating),
                comment == null ? null : comment.trim());
        return feedbackRepository.save(feedback);
    }

    public List<Feedback> recent() {
        return feedbackRepository.findTop5ByOrderByCreatedAtDesc();
    }

    public List<Feedback> all() {
        return feedbackRepository.findAllByOrderByCreatedAtDesc();
    }

    @Transactional
    public void delete(@NonNull Long id) {
        feedbackRepository.deleteById(id);
    }

    /** Average ratings for movie, theatre and food service, 0 when no data yet. */
    public Map<String, Double> averages() {
        List<Feedback> all = feedbackRepository.findAll();
        Map<String, Double> averages = new LinkedHashMap<>();
        averages.put("movie", average(all, feedback -> Objects.requireNonNull(feedback).getMovieRating()));
        averages.put("theatre", average(all, feedback -> Objects.requireNonNull(feedback).getTheatreRating()));
        averages.put("food", average(all, feedback -> Objects.requireNonNull(feedback).getFoodRating()));
        return averages;
    }

    private double average(List<Feedback> all, java.util.function.Function<Feedback, Integer> getter) {
        return all.stream()
                .map(getter)
                .filter(r -> r != null && r > 0)
                .mapToInt(rating -> Objects.requireNonNull(rating))
                .average()
                .orElse(0.0);
    }

    private Integer clamp(Integer rating) {
        if (rating == null) {
            return null;
        }
        return Math.max(1, Math.min(5, rating));
    }
}
