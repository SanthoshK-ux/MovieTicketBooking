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
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Controller
public class MovieController {

    private final MovieService movieService;
    private final BookingService bookingService;

    public MovieController(MovieService movieService, BookingService bookingService) {
        this.movieService = movieService;
        this.bookingService = bookingService;
    }

    @GetMapping("/")
    public String home(Model model,
                       @RequestParam(required = false) String search,
                       @RequestParam(required = false) String genre,
                       @RequestParam(required = false) String language,
                       @RequestParam(required = false) String format) {
        List<Movie> all        = movieService.listForCustomers(search, genre, null);
        List<Movie> nowShowing = all.stream().filter(m -> m.getStatus() == MovieStatus.NOW_SHOWING).toList();
        List<Movie> upcoming   = all.stream().filter(m -> m.getStatus() == MovieStatus.UPCOMING).toList();
        List<Movie> featured   = nowShowing.isEmpty() ? all.stream().limit(3).toList()
                                                      : nowShowing.stream().limit(3).toList();

        // Collect all languages and formats for filter strip
        java.util.Set<String> langs   = new java.util.LinkedHashSet<>();
        java.util.Set<String> formats = new java.util.LinkedHashSet<>();
        all.forEach(m -> {
            if (m.getLanguage() != null && !m.getLanguage().isBlank()) langs.add(m.getLanguage());
            if (m.getFormats()  != null && !m.getFormats().isBlank())  {
                for (String f : m.getFormats().split(",")) {
                    String t = f.trim();
                    if (!t.isEmpty()) formats.add(t);
                }
            }
        });

        model.addAttribute("nowShowing",       nowShowing);
        model.addAttribute("upcoming",         upcoming);
        model.addAttribute("featured",         featured);
        model.addAttribute("hasFeatured",      !featured.isEmpty());
        model.addAttribute("genres",           movieService.allGenres());
        model.addAttribute("languages",        langs);
        model.addAttribute("formats",          formats);
        model.addAttribute("search",           search   == null ? "" : search);
        model.addAttribute("selectedGenre",    genre    == null ? "" : genre);
        model.addAttribute("selectedLanguage", language == null ? "" : language);
        model.addAttribute("selectedFormat",   format   == null ? "" : format);
        model.addAttribute("posterOf",         movieService);   // ← this was missing
        return "customer/dashboard";
    }

    @GetMapping("/movies")
    public String movies(Model model,
                         @RequestParam(required = false) String search,
                         @RequestParam(required = false) String genre,
                         @RequestParam(required = false) String status) {
        model.addAttribute("movies",         movieService.listForCustomers(search, genre, status));
        model.addAttribute("genres",         movieService.allGenres());
        model.addAttribute("search",         search == null ? "" : search);
        model.addAttribute("selectedGenre",  genre  == null ? "" : genre);
        model.addAttribute("selectedStatus", status == null ? "" : status);
        model.addAttribute("posterOf",       movieService);
        return "customer/movies";
    }

    @GetMapping("/movies/{id}")
    public String movieDetails(@PathVariable Long id, Model model, Principal principal) {
        Movie      movie  = movieService.findById(id);
        List<Show> shows  = bookingService.showsForMovie(id);

        // Use Integer maps so Thymeleaf arithmetic never fails
        Map<Long, Integer> totalSeats  = new HashMap<>();
        Map<Long, Integer> bookedSeats = new HashMap<>();
        for (Show s : shows) {
            totalSeats.put(s.getId(),  bookingService.seatsForShow(s.getId()).size());
            bookedSeats.put(s.getId(), bookingService.bookedSeatIds(s.getId()).size());
        }

        model.addAttribute("movie",       movie);
        model.addAttribute("poster",      movieService.posterOf(movie));
        model.addAttribute("shows",       shows);
        model.addAttribute("totalSeats",  totalSeats);
        model.addAttribute("bookedSeats", bookedSeats);
        model.addAttribute("isLoggedIn",  principal != null);
        return "customer/movie-details";
    }
}
