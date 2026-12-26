package com.moviebooking.controller;

import com.moviebooking.model.*;
import com.moviebooking.repository.BookingRepository;
import com.moviebooking.repository.ScreenRepository;
import com.moviebooking.repository.SeatRepository;
import com.moviebooking.repository.ShowRepository;
import com.moviebooking.repository.TheatreRepository;
import com.moviebooking.repository.UserRepository;
import com.moviebooking.service.*;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Admin area: dashboard, movie + poster management, shows/theatres/screens,
 * food management, queue monitor, feedback management and the ticket scanner page.
 */
@Controller
@RequestMapping("/admin")
public class AdminController {

    private final MovieService movieService;
    private final BookingService bookingService;
    private final FoodService foodService;
    private final QueueService queueService;
    private final FeedbackService feedbackService;
    private final UserRepository userRepository;
    private final TheatreRepository theatreRepository;
    private final ScreenRepository screenRepository;
    private final ShowRepository showRepository;
    private final SeatRepository seatRepository;
    private final BookingRepository bookingRepository;

    public AdminController(MovieService movieService, BookingService bookingService,
                           FoodService foodService, QueueService queueService,
                           FeedbackService feedbackService, UserRepository userRepository,
                           TheatreRepository theatreRepository, ScreenRepository screenRepository,
                           ShowRepository showRepository, SeatRepository seatRepository,
                           BookingRepository bookingRepository) {
        this.movieService = movieService;
        this.bookingService = bookingService;
        this.foodService = foodService;
        this.queueService = queueService;
        this.feedbackService = feedbackService;
        this.userRepository = userRepository;
        this.theatreRepository = theatreRepository;
        this.screenRepository = screenRepository;
        this.showRepository = showRepository;
        this.seatRepository = seatRepository;
        this.bookingRepository = bookingRepository;
    }

    // ------------------------------------------------------------- dashboard

    @GetMapping("/dashboard")
    public String dashboard(Model model) {
        model.addAttribute("totalMovies", movieService.findAll().size());
        model.addAttribute("totalCustomers", userRepository.countByRole(Role.CUSTOMER));
        model.addAttribute("totalBookings", bookingService.totalBookings());
        model.addAttribute("totalShows", showRepository.count());
        model.addAttribute("totalFoodOrders", foodService.totalOrders());
        model.addAttribute("activeQueue", queueService.activeCount());
        model.addAttribute("scans", bookingService.recentTicketScans());
        model.addAttribute("recentBookings", bookingService.recentBookings());
        model.addAttribute("feedback", feedbackService.recent());
        model.addAttribute("foodOrders", foodService.recentOrders());
        var perDay = bookingService.bookingsPerDayLast7Days();
        model.addAttribute("chartLabels", new ArrayList<>(perDay.keySet()));
        model.addAttribute("chartValues", new ArrayList<>(perDay.values()));
        return "admin/dashboard";
    }

    // ---------------------------------------------------------------- movies

    @GetMapping("/movies")
    public String movies(Model model,
                          @RequestParam(required = false) Long edit,
                          @RequestParam(required = false) String message) {
        model.addAttribute("movies", movieService.findAll());
        model.addAttribute("posterOf", movieService);
        model.addAttribute("editMovie", edit == null ? new Movie() : movieService.findById(edit));
        model.addAttribute("message", message);
        return "admin/movies";
    }

    @PostMapping("/movies/save")
    public String saveMovie(@RequestParam(required = false) Long id,
                            @RequestParam String title,
                            @RequestParam(required = false) String description,
                            @RequestParam(required = false) String genre,
                            @RequestParam(required = false) String language,
                            @RequestParam(required = false) Integer durationMinutes,
                            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate releaseDate,
                            @RequestParam String status,
                            @RequestParam(required = false) MultipartFile poster,
                            RedirectAttributes redirect) {
        movieService.save(id, title, description, genre, language, durationMinutes,
                releaseDate, MovieStatus.valueOf(status), poster);
        redirect.addFlashAttribute("message", "Movie saved successfully.");
        return "redirect:/admin/movies";
    }

    @PostMapping("/movies/{id}/delete")
    public String deleteMovie(@PathVariable @NonNull Long id, RedirectAttributes redirect) {
        movieService.delete(id);
        redirect.addFlashAttribute("message", "Movie deleted.");
        return "redirect:/admin/movies";
    }

    // ----------------------------------------------------------------- shows

    @GetMapping("/shows")
    public String shows(Model model, @RequestParam(required = false) String message) {
        model.addAttribute("shows", showRepository.findAll());
        model.addAttribute("movies", movieService.findAll());
        model.addAttribute("theatres", theatreRepository.findAllByOrderByNameAsc());
        model.addAttribute("screens", screenRepository.findAllByOrderByIdAsc());
        model.addAttribute("message", message);
        return "admin/shows";
    }

    @PostMapping("/shows/save")
    public String saveShow(@RequestParam Long movieId,
                           @RequestParam Long screenId,
                           @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate showDate,
                           @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.TIME) LocalTime showTime,
                           @RequestParam BigDecimal price,
                           RedirectAttributes redirect) {
        if (showRepository.existsByScreenIdAndShowDateAndShowTime(screenId, showDate, showTime)) {
            redirect.addFlashAttribute("message", "A show already exists on this screen at that date and time.");
            return "redirect:/admin/shows";
        }
        Movie movie = movieService.findById(java.util.Objects.requireNonNull(movieId));
        Screen screen = screenRepository.findById(java.util.Objects.requireNonNull(screenId))
                .orElseThrow(() -> new IllegalArgumentException("Screen not found."));
        if (price.signum() <= 0) {
            throw new IllegalArgumentException("Ticket price must be greater than zero.");
        }
        Show show = showRepository.save(new Show(movie, screen, showDate, showTime, price));
        if (seatRepository.countByShowId(show.getId()) == 0) {
            List<Seat> seats = new ArrayList<>();
            for (int row = 0; row < screen.getTotalRows(); row++) {
                for (int col = 1; col <= screen.getTotalCols(); col++) {
                    seats.add(new Seat(show, Character.toString((char) ('A' + row)) + col, row, col, row < 2));
                }
            }
            seatRepository.saveAll(seats);
        }
        redirect.addFlashAttribute("message", "Show scheduled with " + seatRepository.countByShowId(show.getId()) + " seats.");
        return "redirect:/admin/shows";
    }

    @PostMapping("/shows/{id}/delete")
    public String deleteShow(@PathVariable @NonNull Long id, RedirectAttributes redirect) {
        if (bookingRepository.existsByShowId(id)) {
            redirect.addFlashAttribute("message", "Cannot delete a show that already has bookings.");
            return "redirect:/admin/shows";
        }
        seatRepository.deleteByShowId(id);
        showRepository.deleteById(java.util.Objects.requireNonNull(id));
        redirect.addFlashAttribute("message", "Show deleted.");
        return "redirect:/admin/shows";
    }

    @PostMapping("/theatres/save")
    public String saveTheatre(@RequestParam String name,
                              @RequestParam(required = false) String city,
                              @RequestParam(required = false) String address,
                              RedirectAttributes redirect) {
        theatreRepository.save(new Theatre(name, city, address));
        redirect.addFlashAttribute("message", "Theatre saved.");
        return "redirect:/admin/shows";
    }

    @PostMapping("/screens/save")
    public String saveScreen(@RequestParam Long theatreId,
                             @RequestParam String name,
                             @RequestParam Integer rows,
                             @RequestParam Integer cols,
                             RedirectAttributes redirect) {
        Theatre theatre = theatreRepository.findById(java.util.Objects.requireNonNull(theatreId))
                .orElseThrow(() -> new IllegalArgumentException("Theatre not found."));
        screenRepository.save(new Screen(theatre, name,
                Math.max(3, Math.min(rows == null ? 10 : rows, 20)),
                Math.max(4, Math.min(cols == null ? 12 : cols, 24))));
        redirect.addFlashAttribute("message", "Screen saved.");
        return "redirect:/admin/shows";
    }

    // ------------------------------------------------------------------ food

    @GetMapping("/food")
    public String food(Model model,
                       @RequestParam(required = false) Long edit,
                       @RequestParam(required = false) String message) {
        model.addAttribute("items", foodService.menu());
        model.addAttribute("imageOf", foodService);
        model.addAttribute("editItem", edit == null ? new FoodItem()
                : foodService.menu().stream().filter(i -> i.getId().equals(edit)).findFirst().orElse(new FoodItem()));
        model.addAttribute("orders", foodService.allOrders());
        model.addAttribute("message", message);
        return "admin/food-management";
    }

    @PostMapping("/food/save")
    public String saveFood(@RequestParam(required = false) Long id,
                           @RequestParam String name,
                           @RequestParam(required = false) String description,
                           @RequestParam(required = false) String category,
                           @RequestParam BigDecimal price,
                           @RequestParam(required = false) MultipartFile image,
                           RedirectAttributes redirect) {
        foodService.save(id, name, description, category, price, image);
        redirect.addFlashAttribute("message", "Food item saved.");
        return "redirect:/admin/food";
    }

    @PostMapping("/food/{id}/delete")
    public String deleteFood(@PathVariable @NonNull Long id, RedirectAttributes redirect) {
        foodService.delete(id);
        redirect.addFlashAttribute("message", "Food item deleted.");
        return "redirect:/admin/food";
    }

    @PostMapping("/food/orders/{id}/status")
    public String foodOrderStatus(@PathVariable @NonNull Long id,
                                  @RequestParam String status, RedirectAttributes redirect) {
        foodService.updateStatus(id, FoodOrderStatus.valueOf(status));
        redirect.addFlashAttribute("message", "Order status updated.");
        return "redirect:/admin/food";
    }

    // ----------------------------------------------------------------- queue

    @GetMapping("/queue")
    public String queue(Model model, @RequestParam(required = false) String message) {
        model.addAttribute("entries", queueService.allEntries());
        model.addAttribute("serving", queueService.currentServing());
        model.addAttribute("waitingCount", queueService.waitingCount());
        model.addAttribute("message", message);
        return "admin/queue-monitor";
    }

    @PostMapping("/queue/next")
    public String queueNext(RedirectAttributes redirect) {
        QueueEntry called = queueService.callNext();
        redirect.addFlashAttribute("message", called == null
                ? "No customers waiting."
                : "Now serving queue number " + called.getQueueNumber() + ".");
        return "redirect:/admin/queue";
    }

    @PostMapping("/queue/{id}/complete")
    public String queueComplete(@PathVariable @NonNull Long id, RedirectAttributes redirect) {
        queueService.complete(id);
        redirect.addFlashAttribute("message", "Queue entry completed.");
        return "redirect:/admin/queue";
    }

    @PostMapping("/queue/{id}/cancel")
    public String queueCancel(@PathVariable @NonNull Long id, RedirectAttributes redirect) {
        queueService.cancel(id);
        redirect.addFlashAttribute("message", "Queue entry cancelled.");
        return "redirect:/admin/queue";
    }

    // -------------------------------------------------------------- feedback

    @GetMapping("/feedback")
    public String feedback(Model model) {
        model.addAttribute("feedbackList", feedbackService.all());
        model.addAttribute("averages", feedbackService.averages());
        return "admin/feedback";
    }

    @PostMapping("/feedback/{id}/delete")
    public String deleteFeedback(@PathVariable @NonNull Long id, RedirectAttributes redirect) {
        feedbackService.delete(id);
        redirect.addFlashAttribute("message", "Feedback removed.");
        return "redirect:/admin/feedback";
    }

    // --------------------------------------------------------------- scanner

    @GetMapping("/scanner")
    public String scanner() {
        return "admin/ticket-scanner";
    }
}
