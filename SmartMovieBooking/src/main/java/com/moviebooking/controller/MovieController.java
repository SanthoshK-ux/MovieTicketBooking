package com.moviebooking.controller;

import com.moviebooking.model.Movie;
import com.moviebooking.model.MovieStatus;
import com.moviebooking.model.Show;
import com.moviebooking.service.BookingService;
import com.moviebooking.service.MovieService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

import java.security.Principal;
import java.util.*;

@Controller
public class MovieController {

    private final MovieService movieService;
    private final BookingService bookingService;

    public MovieController(MovieService movieService, BookingService bookingService) {
        this.movieService = movieService;
        this.bookingService = bookingService;
    }

    // ------------------------------------------------------------------ home

    @GetMapping("/")
    public String home(Model model,
                       @RequestParam(required = false) String search,
                       @RequestParam(required = false) String genre,
                       @RequestParam(required = false) String language,
                       @RequestParam(required = false) String format) {

        List<Movie> all        = movieService.listForCustomers(search, genre, null);
        List<Movie> nowShowing = all.stream().filter(m -> m.getStatus() == MovieStatus.NOW_SHOWING).toList();
        List<Movie> upcoming   = all.stream().filter(m -> m.getStatus() == MovieStatus.UPCOMING).toList();
        List<Movie> featured   = nowShowing.isEmpty()
                ? all.stream().limit(3).toList()
                : nowShowing.stream().limit(3).toList();

        model.addAttribute("nowShowing",       nowShowing);
        model.addAttribute("upcoming",         upcoming);
        model.addAttribute("featured",         featured);
        model.addAttribute("hasFeatured",      !featured.isEmpty());
        model.addAttribute("genres",           movieService.allGenres());
        model.addAttribute("languages",        collectLanguages(all));
        model.addAttribute("formats",          collectFormats(all));
        model.addAttribute("search",           nvl(search));
        model.addAttribute("selectedGenre",    nvl(genre));
        model.addAttribute("selectedLanguage", nvl(language));
        model.addAttribute("selectedFormat",   nvl(format));
        model.addAttribute("posterOf",         movieService);
        return "customer/dashboard";
    }

    // -------------------------------------------------------------- movie list

    @GetMapping("/movies")
    public String movies(Model model,
                         @RequestParam(required = false) String search,
                         @RequestParam(required = false) String genre,
                         @RequestParam(required = false) String language,
                         @RequestParam(required = false) String format,
                         @RequestParam(required = false) String status) {

        List<Movie> all = movieService.listForCustomers(search, genre, status);

        // Apply language filter if set
        if (language != null && !language.isBlank()) {
            all = all.stream()
                    .filter(m -> language.equalsIgnoreCase(m.getLanguage()))
                    .toList();
        }
        // Apply format filter if set
        if (format != null && !format.isBlank()) {
            final String fmt = format;
            all = all.stream()
                    .filter(m -> m.getFormats() != null && m.getFormats().contains(fmt))
                    .toList();
        }

        List<Movie> allMovies = movieService.findAll();

        model.addAttribute("movies",           all);
        model.addAttribute("nowShowing",       all.stream().filter(m -> m.getStatus() == MovieStatus.NOW_SHOWING).toList());
        model.addAttribute("upcoming",         all.stream().filter(m -> m.getStatus() == MovieStatus.UPCOMING).toList());
        model.addAttribute("genres",           movieService.allGenres());
        model.addAttribute("languages",        collectLanguages(allMovies));
        model.addAttribute("formats",          collectFormats(allMovies));
        model.addAttribute("search",           nvl(search));
        model.addAttribute("selectedGenre",    nvl(genre));
        model.addAttribute("selectedLanguage", nvl(language));
        model.addAttribute("selectedFormat",   nvl(format));
        model.addAttribute("selectedStatus",   nvl(status));
        model.addAttribute("posterOf",         movieService);
        return "customer/movies";
    }

    // ------------------------------------------------------------ movie details

    @GetMapping("/movies/{id}")
    public String movieDetails(@PathVariable Long id, Model model, Principal principal) {
        Movie      movie  = movieService.findById(id);
        List<Show> shows  = bookingService.showsForMovie(id);

        Map<Long, Integer> totalSeats  = new HashMap<>();
        Map<Long, Integer> bookedSeats = new HashMap<>();
        for (Show s : shows) {
            totalSeats.put(s.getId(),  bookingService.seatsForShow(s.getId()).size());
            bookedSeats.put(s.getId(), bookingService.bookedSeatIds(s.getId()).size());
        }

        model.addAttribute("movie",       movie);
        model.addAttribute("poster",      movieService.posterOf(movie));
        model.addAttribute("posterOf",    movieService);
        model.addAttribute("shows",       shows);
        model.addAttribute("totalSeats",  totalSeats);
        model.addAttribute("bookedSeats", bookedSeats);
        model.addAttribute("isLoggedIn",  principal != null);
        return "customer/movie-details";
    }

    // ---------------------------------------------------------------- helpers

    private String nvl(String s) {
        return s == null ? "" : s;
    }

    private Set<String> collectLanguages(List<Movie> movies) {
        Set<String> set = new LinkedHashSet<>();
        movies.forEach(m -> {
            if (m.getLanguage() != null && !m.getLanguage().isBlank())
                set.add(m.getLanguage());
        });
        return set;
    }

    private Set<String> collectFormats(List<Movie> movies) {
        Set<String> set = new LinkedHashSet<>();
        movies.forEach(m -> {
            if (m.getFormats() != null && !m.getFormats().isBlank()) {
                for (String f : m.getFormats().split(",")) {
                    String t = f.trim();
                    if (!t.isEmpty()) set.add(t);
                }
            }
        });
        return set;
    }
}
