package com.moviebooking.controller;

import com.moviebooking.model.Feedback;
import com.moviebooking.model.Movie;
import com.moviebooking.model.MovieStatus;
import com.moviebooking.model.Show;
import com.moviebooking.model.Theatre;
import com.moviebooking.repository.FeedbackRepository;
import com.moviebooking.repository.TheatreRepository;
import com.moviebooking.service.BookingService;
import com.moviebooking.service.MovieService;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

import java.security.Principal;
import java.time.LocalDate;
import java.util.*;
import org.springframework.lang.NonNull;

@Controller
public class MovieController {

    private final MovieService movieService;
    private final BookingService bookingService;
    private final FeedbackRepository feedbackRepository;
    private final TheatreRepository theatreRepository;

    public MovieController(MovieService movieService,
                           BookingService bookingService,
                           FeedbackRepository feedbackRepository,
                           TheatreRepository theatreRepository) {
        this.movieService = movieService;
        this.bookingService = bookingService;
        this.feedbackRepository = feedbackRepository;
        this.theatreRepository = theatreRepository;
    }

    // ---------------------------------------------------------------- home

    @GetMapping("/")
    public String home(Model model,
                       @RequestParam(required = false) String search,
                       @RequestParam(required = false) String genre,
                       @RequestParam(required = false) String language,
                       @RequestParam(required = false) String format) {
        List<Movie> all = movieService.listForCustomers(search, genre, language, null, format);
        List<Movie> nowShowing = all.stream().filter(m -> m.getStatus() == MovieStatus.NOW_SHOWING).toList();
        List<Movie> upcoming = all.stream().filter(m -> m.getStatus() == MovieStatus.UPCOMING).toList();
        List<Movie> featured = nowShowing.stream().limit(5).toList();

        if (featured.isEmpty()) {
            featured = all.stream().limit(5).toList();
        }

        List<Theatre> theatres = theatreRepository.findAllByOrderByNameAsc();

        model.addAttribute("nowShowing", nowShowing);
        model.addAttribute("upcoming", upcoming);
        model.addAttribute("featured", featured);
        model.addAttribute("theatres", theatres);
        model.addAttribute("posterOf", movieService);
        model.addAttribute("genres", movieService.allGenres());
        model.addAttribute("languages", movieService.allLanguages());
        model.addAttribute("formats", movieService.allFormats());
        model.addAttribute("search", search == null ? "" : search);
        model.addAttribute("selectedGenre", genre == null ? "" : genre);
        model.addAttribute("selectedLanguage", language == null ? "" : language);
        model.addAttribute("selectedFormat", format == null ? "" : format);
        model.addAttribute("hasFeatured", !featured.isEmpty());
        return "customer/dashboard";
    }

    // ------------------------------------------------------------ movie list

    @GetMapping("/movies")
    public String movies(Model model,
                         @RequestParam(required = false) String search,
                         @RequestParam(required = false) String genre,
                         @RequestParam(required = false) String language,
                         @RequestParam(required = false) String status,
                         @RequestParam(required = false) String format) {
        List<Movie> filtered = movieService.listForCustomers(search, genre, language, status, format);
        long upcomingCount = movieService.findAll().stream()
                .filter(m -> m.getStatus() == MovieStatus.UPCOMING)
                .count();
        model.addAttribute("movies", filtered);
        model.addAttribute("upcomingCount", upcomingCount);
        model.addAttribute("posterOf", movieService);
        model.addAttribute("genres", movieService.allGenres());
        model.addAttribute("languages", movieService.allLanguages());
        model.addAttribute("formats", movieService.allFormats());
        model.addAttribute("search", search == null ? "" : search);
        model.addAttribute("selectedGenre", genre == null ? "" : genre);
        model.addAttribute("selectedLanguage", language == null ? "" : language);
        model.addAttribute("selectedStatus", status == null ? "" : status);
        model.addAttribute("selectedFormat", format == null ? "" : format);
        return "customer/movies";
    }

    // ---------------------------------------------------------- movie details

    @GetMapping("/movies/{id}")
    public String movieDetails(@PathVariable @NonNull Long id,
                               @RequestParam(required = false) String city,
                               HttpSession session,
                               Model model,
                               Principal principal) {
        Movie movie = movieService.findById(id);
        List<Show> allShows = bookingService.showsForMovie(id);

        String activeCity = city != null && !city.isBlank()
                ? city.trim()
                : (session.getAttribute("selectedCity") != null ? session.getAttribute("selectedCity").toString() : "Chennai");
        if (city != null && !city.isBlank()) {
            session.setAttribute("selectedCity", activeCity);
        }

        List<Show> shows = "All".equalsIgnoreCase(activeCity)
                ? allShows
                : allShows.stream()
                        .filter(s -> activeCity.equalsIgnoreCase(s.getScreen().getTheatre().getCity()))
                        .toList();

        // If selected city has no shows for this movie, show all available cities seamlessly
        String displayCity = activeCity;
        if (shows.isEmpty() && !allShows.isEmpty()) {
            shows = allShows;
            displayCity = "All";
        }

        Map<Long, Integer> totalSeats = bookingService.totalSeatsByShowForMovie(id);
        Map<Long, Integer> bookedSeats = bookingService.bookedSeatsByShowForMovie(id);
        for (Show show : shows) {
            Long showId = Objects.requireNonNull(show.getId());
            totalSeats.putIfAbsent(showId, 0);
            bookedSeats.putIfAbsent(showId, 0);
        }

        Map<LocalDate, Map<Long, List<Show>>> showsByDateAndTheatre = new TreeMap<>();
        Map<Long, Theatre> theatreMap = new LinkedHashMap<>();
        for (Show s : shows) {
            Theatre t = s.getScreen().getTheatre();
            theatreMap.putIfAbsent(t.getId(), t);
            showsByDateAndTheatre
                    .computeIfAbsent(s.getShowDate(), d -> new LinkedHashMap<>())
                    .computeIfAbsent(t.getId(), tid -> new ArrayList<>())
                    .add(s);
        }

        List<String> castList = movie.getCastInfo() == null || movie.getCastInfo().isBlank()
                ? List.of()
                : Arrays.stream(movie.getCastInfo().split(","))
                        .map(value -> Objects.requireNonNull(value).trim()).filter(s -> !s.isEmpty()).toList();
        List<String> formatList = movie.getFormats() == null || movie.getFormats().isBlank()
                ? List.of("2D")
                : Arrays.stream(movie.getFormats().split(","))
                        .map(value -> Objects.requireNonNull(value).trim()).filter(s -> !s.isEmpty()).toList();
        List<Feedback> movieReviews = feedbackRepository.findByMovieId(id);

        model.addAttribute("movie", movie);
        model.addAttribute("poster", movieService.posterOf(movie));
        model.addAttribute("shows", shows);
        model.addAttribute("totalAllShows", allShows.size());
        model.addAttribute("displayCity", displayCity);
        model.addAttribute("showDates", new ArrayList<>(showsByDateAndTheatre.keySet()));
        model.addAttribute("showsByDateAndTheatre", showsByDateAndTheatre);
        model.addAttribute("theatreMap", theatreMap);
        model.addAttribute("totalSeats", totalSeats);
        model.addAttribute("bookedSeats", bookedSeats);
        model.addAttribute("castList", castList);
        model.addAttribute("formatList", formatList);
        model.addAttribute("movieReviews", movieReviews);
        model.addAttribute("isLoggedIn", principal != null);
        return "customer/movie-details";
    }
}
