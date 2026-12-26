package com.moviebooking.service;

import com.moviebooking.model.Movie;
import com.moviebooking.model.MovieStatus;
import com.moviebooking.model.Show;
import com.moviebooking.repository.BookingRepository;
import com.moviebooking.repository.FeedbackRepository;
import com.moviebooking.repository.MovieRepository;
import com.moviebooking.repository.SeatRepository;
import com.moviebooking.repository.ShowRepository;

import org.springframework.lang.NonNull;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

@Service
public class MovieService {

    public static final String DEFAULT_POSTER = "/images/movies/default.svg";

    private final MovieRepository movieRepository;
    private final ShowRepository showRepository;
    private final SeatRepository seatRepository;
    private final BookingRepository bookingRepository;
    private final FeedbackRepository feedbackRepository;
    private final FileStorageService fileStorage;

    public MovieService(MovieRepository movieRepository,
                        ShowRepository showRepository,
                        SeatRepository seatRepository,
                        BookingRepository bookingRepository,
                        FeedbackRepository feedbackRepository,
                        FileStorageService fileStorage) {
        this.movieRepository = movieRepository;
        this.showRepository = showRepository;
        this.seatRepository = seatRepository;
        this.bookingRepository = bookingRepository;
        this.feedbackRepository = feedbackRepository;
        this.fileStorage = fileStorage;
    }

    public List<Movie> findAll() {
        return movieRepository.findAll();
    }

    public Movie findById(@NonNull Long id) {
        return movieRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Movie not found."));
    }

    /** Public poster URL, falling back to the bundled default poster. */
    public String posterOf(Movie movie) {
        return movie.getPosterUrl() == null || movie.getPosterUrl().isBlank()
                ? DEFAULT_POSTER : movie.getPosterUrl();
    }

    public List<Movie> listForCustomers(String search, String genre, String status) {
        return listForCustomers(search, genre, null, status, null);
    }

    public List<Movie> listForCustomers(String search, String genre, String language, String status) {
        return listForCustomers(search, genre, language, status, null);
    }

    public List<Movie> listForCustomers(String search, String genre, String language, String status, String format) {
        List<Movie> movies = movieRepository.findAll();
        String q = search == null ? "" : search.trim().toLowerCase();
        return movies.stream()
                .filter(m -> q.isEmpty()
                        || m.getTitle().toLowerCase().contains(q)
                        || (m.getGenre() != null && m.getGenre().toLowerCase().contains(q))
                        || (m.getLanguage() != null && m.getLanguage().toLowerCase().contains(q))
                        || (m.getCastInfo() != null && m.getCastInfo().toLowerCase().contains(q))
                        || (m.getDirector() != null && m.getDirector().toLowerCase().contains(q)))
                .filter(m -> genre == null || genre.isBlank()
                        || (m.getGenre() != null && m.getGenre().toLowerCase().contains(genre.trim().toLowerCase())))
                .filter(m -> language == null || language.isBlank()
                        || (m.getLanguage() != null && m.getLanguage().equalsIgnoreCase(language.trim())))
                .filter(m -> status == null || status.isBlank()
                        || m.getStatus().name().equalsIgnoreCase(status.trim()))
                .filter(m -> format == null || format.isBlank()
                        || (m.getFormats() != null && java.util.Arrays.stream(m.getFormats().split(","))
                                .map(value -> Objects.requireNonNull(value).trim())
                                .anyMatch(f -> f.equalsIgnoreCase(format.trim()))))
                .sorted((a, b) -> {
                    if (a.getReleaseDate() != null && b.getReleaseDate() != null) {
                        int cmp = b.getReleaseDate().compareTo(a.getReleaseDate());
                        if (cmp != 0) return cmp;
                    }
                    return a.getTitle().compareToIgnoreCase(b.getTitle());
                })
                .toList();
    }

    public Set<String> allGenres() {
        Set<String> genres = new LinkedHashSet<>();
        movieRepository.findAll().forEach(m -> {
            if (m.getGenre() != null && !m.getGenre().isBlank()) {
                for (String g : m.getGenre().split(",")) {
                    String trimmed = g.trim();
                    if (!trimmed.isEmpty()) genres.add(trimmed);
                }
            }
        });
        return genres;
    }

    public Set<String> allLanguages() {
        Set<String> languages = new LinkedHashSet<>();
        movieRepository.findAll().forEach(m -> {
            if (m.getLanguage() != null && !m.getLanguage().isBlank()) {
                languages.add(m.getLanguage().trim());
            }
        });
        return languages;
    }

    public Set<String> allFormats() {
        Set<String> formats = new LinkedHashSet<>();
        movieRepository.findAll().forEach(m -> {
            if (m.getFormats() != null && !m.getFormats().isBlank()) {
                for (String f : m.getFormats().split(",")) {
                    String trimmed = f.trim();
                    if (!trimmed.isEmpty()) formats.add(trimmed);
                }
            }
        });
        return formats;
    }

    @Transactional
    public Movie save(Long id, String title, String description, String genre, String language,
                      Integer durationMinutes, LocalDate releaseDate, MovieStatus status,
                      MultipartFile posterFile) {
        if (title == null || title.isBlank()) {
            throw new IllegalArgumentException("Movie title is required.");
        }
        Movie movie = id == null ? new Movie() : findById(id);
        movie.setTitle(title.trim());
        movie.setDescription(description);
        movie.setGenre(genre);
        movie.setLanguage(language);
        movie.setDurationMinutes(durationMinutes);
        movie.setReleaseDate(releaseDate);
        movie.setStatus(status == null ? MovieStatus.NOW_SHOWING : status);
        movie.setPosterUrl(fileStorage.storeImage(posterFile, "movies", movie.getPosterUrl()));
        return movieRepository.save(movie);
    }

    @Transactional
    public void delete(@NonNull Long id) {
        Movie movie = findById(id);
        List<Show> shows = showRepository.findByMovieIdOrderByShowDateAscShowTimeAsc(movie.getId());
        for (Show show : shows) {
            if (bookingRepository.existsByShowId(show.getId())) {
                throw new IllegalStateException("Cannot delete this movie because one or more of its shows have existing bookings.");
            }
        }
        feedbackRepository.findByMovieId(movie.getId()).forEach(f -> {
            f.setMovie(null);
            feedbackRepository.save(f);
        });
        for (Show show : shows) {
            seatRepository.deleteByShowId(show.getId());
            showRepository.deleteById(Objects.requireNonNull(show.getId()));
        }
        movieRepository.delete(movie);
    }
}
