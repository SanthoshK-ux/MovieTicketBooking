package com.moviebooking.repository;

import com.moviebooking.model.FoodItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface FoodRepository extends JpaRepository<FoodItem, Long> {

    List<FoodItem> findAllByOrderByNameAsc();

    List<FoodItem> findByCategoryOrderByNameAsc(String category);
}
