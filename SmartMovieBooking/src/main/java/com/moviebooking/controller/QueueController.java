package com.moviebooking.controller;

import com.moviebooking.model.QueueEntry;
import com.moviebooking.model.User;
import com.moviebooking.service.AuthService;
import com.moviebooking.service.QueueService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Customer virtual food-counter queue: join, leave, live status and polling API.
 */
@Controller
public class QueueController {

    private final QueueService queueService;
    private final AuthService authService;

    public QueueController(QueueService queueService, AuthService authService) {
        this.queueService = queueService;
        this.authService = authService;
    }

    @GetMapping("/queue/status")
    public String statusPage(Authentication authentication, Model model) {
        model.addAttribute("serving", queueService.currentServing());
        model.addAttribute("waitingCount", queueService.waitingCount());
        model.addAttribute("entries", queueService.activeEntries());
        if (authentication != null && !(authentication instanceof AnonymousAuthenticationToken)) {
            User user = authService.findByEmail(java.util.Objects.requireNonNull(authentication.getName()));
            QueueEntry mine = queueService.myActiveEntry(user);
            model.addAttribute("myEntry", mine);
            model.addAttribute("myPosition", mine == null ? 0 : queueService.positionOf(mine));
            model.addAttribute("myEta", mine == null ? 0 : queueService.estimatedWaitMinutes(mine));
        }
        return "customer/queue-status";
    }

    @PostMapping("/queue/join")
    public String join(Authentication authentication, RedirectAttributes redirect) {
        User user = authService.findByEmail(java.util.Objects.requireNonNull(authentication.getName()));
        QueueEntry entry = queueService.join(user);
        redirect.addFlashAttribute("message", "You joined the queue. Your number is " + entry.getQueueNumber() + ".");
        return "redirect:/queue/status";
    }

    @PostMapping("/queue/leave")
    public String leave(Authentication authentication, RedirectAttributes redirect) {
        User user = authService.findByEmail(java.util.Objects.requireNonNull(authentication.getName()));
        queueService.leave(user);
        redirect.addFlashAttribute("message", "You left the queue.");
        return "redirect:/queue/status";
    }

    /** Lightweight JSON snapshot polled by virtual-queue.js. */
    @GetMapping("/queue/api/status")
    public ResponseEntity<Map<String, Object>> apiStatus(Authentication authentication) {
        Map<String, Object> data = new LinkedHashMap<>();
        QueueEntry serving = queueService.currentServing();
        data.put("serving", serving == null ? null : serving.getQueueNumber());
        data.put("waiting", queueService.waitingCount());
        data.put("active", queueService.activeCount());
        if (authentication != null && authentication.isAuthenticated()
                && !(authentication instanceof AnonymousAuthenticationToken)) {
            User user = authService.findByEmail(java.util.Objects.requireNonNull(authentication.getName()));
            QueueEntry mine = queueService.myActiveEntry(user);
            data.put("myNumber", mine == null ? null : mine.getQueueNumber());
            data.put("myPosition", mine == null ? 0 : queueService.positionOf(mine));
            data.put("myEta", mine == null ? 0 : queueService.estimatedWaitMinutes(mine));
        }
        return ResponseEntity.ok(data);
    }
}
