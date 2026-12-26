package com.moviebooking.repository;

import com.moviebooking.model.Screen;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ScreenRepository extends JpaRepository<Screen, Long> {

    List<Screen> findAllByOrderByIdAsc();

    List<Screen> findByTheatreIdOrderByIdAsc(Long theatreId);
}
