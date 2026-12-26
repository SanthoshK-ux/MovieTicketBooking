package com.moviebooking.controller;

import com.moviebooking.model.Theatre;
import com.moviebooking.repository.TheatreRepository;
import jakarta.servlet.http.HttpSession;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Exposes the active BookMyShow city selector across all Thymeleaf views.
 */
@ControllerAdvice(basePackages = "com.moviebooking.controller")
public class CityModelAdvice {

    private final TheatreRepository theatreRepository;

    public CityModelAdvice(TheatreRepository theatreRepository) {
        this.theatreRepository = theatreRepository;
    }

    @ModelAttribute("cities")
    public Set<String> cities() {
        Set<String> set = new LinkedHashSet<>();
        for (Theatre t : theatreRepository.findAllByOrderByNameAsc()) {
            if (t.getCity() != null && !t.getCity().isBlank()) {
                set.add(t.getCity().trim());
            }
        }
        return set;
    }

    @ModelAttribute("selectedCity")
    public String selectedCity(@RequestParam(required = false) String city, HttpSession session) {
        if (city != null && !city.isBlank()) {
            String trimmed = city.trim();
            session.setAttribute("selectedCity", trimmed);
            return trimmed;
        }
        Object stored = session.getAttribute("selectedCity");
        return stored != null ? stored.toString() : "Chennai";
    }
}
