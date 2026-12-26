package com.moviebooking.model;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "movies", indexes = {
        @Index(name = "idx_movies_status", columnList = "status"),
        @Index(name = "idx_movies_title", columnList = "title")
})
public class Movie {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(length = 80)
    private String genre;

    @Column(length = 60)
    private String language;

    @Column(name = "duration_minutes")
    private Integer durationMinutes;

    @Column(name = "release_date")
    private LocalDate releaseDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MovieStatus status = MovieStatus.NOW_SHOWING;

    @Column(name = "poster_url", length = 400)
    private String posterUrl;

    @Column(name = "rating")
    private Double rating;

    @Column(name = "votes", length = 40)
    private String votes;

    @Column(name = "certificate", length = 16)
    private String certificate;

    @Column(name = "formats", length = 120)
    private String formats;

    @Column(name = "cast_info", length = 400)
    private String castInfo;

    @Column(name = "director", length = 120)
    private String director;

    @Column(name = "tagline", length = 200)
    private String tagline;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public Movie() {
    }

    public Movie(String title, String description, String genre, String language,
                 Integer durationMinutes, LocalDate releaseDate, MovieStatus status, String posterUrl) {
        this.title = title;
        this.description = description;
        this.genre = genre;
        this.language = language;
        this.durationMinutes = durationMinutes;
        this.releaseDate = releaseDate;
        this.status = status;
        this.posterUrl = posterUrl;
    }

    public Movie withBmsDetails(Double rating, String votes, String certificate,
                                String formats, String castInfo, String director, String tagline) {
        this.rating = rating;
        this.votes = votes;
        this.certificate = certificate;
        this.formats = formats;
        this.castInfo = castInfo;
        this.director = director;
        this.tagline = tagline;
        return this;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getGenre() { return genre; }
    public void setGenre(String genre) { this.genre = genre; }

    public String getLanguage() { return language; }
    public void setLanguage(String language) { this.language = language; }

    public Integer getDurationMinutes() { return durationMinutes; }
    public void setDurationMinutes(Integer durationMinutes) { this.durationMinutes = durationMinutes; }

    public LocalDate getReleaseDate() { return releaseDate; }
    public void setReleaseDate(LocalDate releaseDate) { this.releaseDate = releaseDate; }

    public MovieStatus getStatus() { return status; }
    public void setStatus(MovieStatus status) { this.status = status; }

    public String getPosterUrl() { return posterUrl; }
    public void setPosterUrl(String posterUrl) { this.posterUrl = posterUrl; }

    public Double getRating() { return rating; }
    public void setRating(Double rating) { this.rating = rating; }

    public String getVotes() { return votes; }
    public void setVotes(String votes) { this.votes = votes; }

    public String getCertificate() { return certificate; }
    public void setCertificate(String certificate) { this.certificate = certificate; }

    public String getFormats() { return formats; }
    public void setFormats(String formats) { this.formats = formats; }

    public String getCastInfo() { return castInfo; }
    public void setCastInfo(String castInfo) { this.castInfo = castInfo; }

    public String getDirector() { return director; }
    public void setDirector(String director) { this.director = director; }

    public String getTagline() { return tagline; }
    public void setTagline(String tagline) { this.tagline = tagline; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
