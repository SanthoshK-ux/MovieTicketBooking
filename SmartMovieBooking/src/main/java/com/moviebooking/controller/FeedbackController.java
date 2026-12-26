package com.moviebooking.controller;

import com.moviebooking.model.User;
import com.moviebooking.service.AuthService;
import com.moviebooking.service.FeedbackService;
import com.moviebooking.service.MovieService;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Customer feedback submission for movies, theatre and food service.
 */
@Controller
public class FeedbackController {

    private final FeedbackService feedbackService;
    private final MovieService movieService;
    private final AuthService authService;

    public FeedbackController(FeedbackService feedbackService, MovieService movieService,
                              AuthService authService) {
        this.feedbackService = feedbackService;
        this.movieService = movieService;
        this.authService = authService;
    }

    @GetMapping("/feedback")
    public String feedbackPage(Model model,
                               @RequestParam(required = false, name = "sent") String sent,
                               @RequestParam(required = false) String message) {
        model.addAttribute("movies", movieService.findAll().stream()
                .filter(m -> m.getStatus() == com.moviebooking.model.MovieStatus.NOW_SHOWING).toList());
        model.addAttribute("sent", sent != null);
        model.addAttribute("message", message);
        return "customer/feedback";
    }

    @PostMapping("/feedback/submit")
    public String submit(Authentication authentication,
                         @RequestParam(required = false) Long movieId,
                         @RequestParam(required = false) Integer movieRating,
                         @RequestParam(required = false) Integer theatreRating,
                         @RequestParam(required = false) Integer foodRating,
                         @RequestParam(required = false) String comment,
                         RedirectAttributes redirect) {
        User user = authService.findByEmail(java.util.Objects.requireNonNull(authentication.getName()));
        feedbackService.submit(user, movieId, movieRating, theatreRating, foodRating, comment);
        redirect.addFlashAttribute("message", "Thank you! Your feedback has been submitted.");
        return "redirect:/feedback?sent";
    }
}
