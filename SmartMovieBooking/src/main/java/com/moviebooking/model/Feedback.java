package com.moviebooking.model;

import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "feedback", indexes = @Index(name = "idx_feedback_created", columnList = "created_at"))
public class Feedback {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "movie_id")
    private Movie movie;

    @Column(name = "movie_rating")
    private Integer movieRating;

    @Column(name = "theatre_rating")
    private Integer theatreRating;

    @Column(name = "food_rating")
    private Integer foodRating;

    @Column(columnDefinition = "TEXT")
    private String comment;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public Feedback() {
    }

    public Feedback(User user, Movie movie, Integer movieRating, Integer theatreRating,
                    Integer foodRating, String comment) {
        this.user = user;
        this.movie = movie;
        this.movieRating = movieRating;
        this.theatreRating = theatreRating;
        this.foodRating = foodRating;
        this.comment = comment;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }

    public Movie getMovie() { return movie; }
    public void setMovie(Movie movie) { this.movie = movie; }

    public Integer getMovieRating() { return movieRating; }
    public void setMovieRating(Integer movieRating) { this.movieRating = movieRating; }

    public Integer getTheatreRating() { return theatreRating; }
    public void setTheatreRating(Integer theatreRating) { this.theatreRating = theatreRating; }

    public Integer getFoodRating() { return foodRating; }
    public void setFoodRating(Integer foodRating) { this.foodRating = foodRating; }

    public String getComment() { return comment; }
    public void setComment(String comment) { this.comment = comment; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
